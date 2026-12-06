package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.OsrmProperties;
import com.trecholog.trecholog_core.dto.routing.GeometriaTrajetoResponse;
import com.trecholog.trecholog_core.dto.routing.OsrmRouteResponse;
import com.trecholog.trecholog_core.dto.routing.TrajetoRotaResponse;
import com.trecholog.trecholog_core.exception.OsrmException;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OsrmRouteService {

    private final OsrmClient client;
    private final OsrmProperties properties;

    public TrajetoRotaResponse consultar(List<CoordenadaGeografica> coordenadas, String perfil) {
        if (!properties.habilitado()) {
            throw new OsrmException(HttpStatus.SERVICE_UNAVAILABLE, "Integração OSRM desabilitada. A sequência continua disponível.");
        }
        if (!properties.perfil().equals(perfil)) {
            throw new OsrmException(HttpStatus.SERVICE_UNAVAILABLE, "O perfil OSRM mudou desde a otimização. Restaure o perfil ou otimize a rota novamente.");
        }
        if (coordenadas.size() < 2 || coordenadas.size() > properties.maxDestinos() + 1
                || coordenadas.stream().anyMatch(coordenada -> coordenada == null || !coordenada.valida())) {
            throw new OsrmException(HttpStatus.UNPROCESSABLE_CONTENT, "Quantidade de destinos ou coordenadas inválidas para consultar o trajeto.");
        }
        List<List<List<Double>>> linhas = new ArrayList<>();
        double distancia = 0;
        double duracao = 0;
        int limite = properties.maxCoordenadasPorConsulta();
        for (int inicio = 0; inicio < coordenadas.size() - 1; inicio += limite - 1) {
            var pontos = coordenadas.subList(inicio, Math.min(inicio + limite, coordenadas.size()));
            var rota = consultarTrecho(pontos, perfil);
            distancia += rota.distance();
            duracao += rota.duration();
            linhas.add(rota.geometry().coordinates().stream().map(List::copyOf).toList());
        }
        if (!Double.isFinite(distancia) || !Double.isFinite(duracao)) {
            throw invalida();
        }
        return new TrajetoRotaResponse(distancia, duracao, new GeometriaTrajetoResponse("MultiLineString", List.copyOf(linhas)),
                Instant.now(), properties.provedor(), perfil, "OSRM / © OpenStreetMap contributors (ODbL)");
    }

    private OsrmRouteResponse.Rota consultarTrecho(List<CoordenadaGeografica> coordenadas, String perfil) {
        String pontos = coordenadas.stream().map(coordenada -> coordenada.longitude() + "," + coordenada.latitude())
                .collect(Collectors.joining(";"));
        var uri = UriComponentsBuilder.fromUri(properties.urlBase()).pathSegment("route", "v1", perfil, pontos)
                .queryParam("alternatives", "false").queryParam("steps", "false")
                .queryParam("overview", "full").queryParam("geometries", "geojson");
        var resposta = client.consultar(uri.build().encode().toUri(), OsrmRouteResponse.class);
        if (resposta != null && "NoRoute".equals(resposta.code())) {
            throw new OsrmException(HttpStatus.UNPROCESSABLE_CONTENT, "O OSRM não encontrou um trajeto pelas vias para todos os destinos.");
        }
        if (resposta == null || !"Ok".equals(resposta.code()) || resposta.routes() == null || resposta.routes().size() != 1) {
            throw invalida();
        }
        var rota = resposta.routes().getFirst();
        validarRota(rota, coordenadas.size() - 1);
        return rota;
    }

    private void validarRota(OsrmRouteResponse.Rota rota, int quantidadeTrechos) {
        if (rota == null || !custoValido(rota.distance()) || !custoValido(rota.duration())
                || rota.legs() == null || rota.legs().size() != quantidadeTrechos
                || rota.legs().stream().anyMatch(trecho -> trecho == null || !custoValido(trecho.distance()) || !custoValido(trecho.duration()))
                || rota.geometry() == null || !"LineString".equals(rota.geometry().type())
                || rota.geometry().coordinates() == null || rota.geometry().coordinates().size() < 2) {
            throw invalida();
        }
        for (var ponto : rota.geometry().coordinates()) {
            if (ponto == null || ponto.size() != 2 || CoordenadaGeografica.de(ponto.get(1), ponto.get(0)).isEmpty()) {
                throw invalida();
            }
        }
        double distanciaTrechos = rota.legs().stream().mapToDouble(OsrmRouteResponse.Trecho::distance).sum();
        double duracaoTrechos = rota.legs().stream().mapToDouble(OsrmRouteResponse.Trecho::duration).sum();
        double tolerancia = Math.max(1, quantidadeTrechos * 0.11);
        if (Math.abs(distanciaTrechos - rota.distance()) > tolerancia || Math.abs(duracaoTrechos - rota.duration()) > tolerancia) {
            throw invalida();
        }
    }

    private boolean custoValido(Double valor) {
        return valor != null && Double.isFinite(valor) && valor >= 0;
    }

    private OsrmException invalida() {
        return new OsrmException(HttpStatus.BAD_GATEWAY, "OSRM retornou geometria, trechos ou estimativas inválidas.");
    }
}
