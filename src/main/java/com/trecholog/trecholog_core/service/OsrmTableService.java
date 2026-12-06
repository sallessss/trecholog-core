package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.OsrmProperties;
import com.trecholog.trecholog_core.dto.optimization.OsrmTableResponse;
import com.trecholog.trecholog_core.exception.OsrmException;
import com.trecholog.trecholog_core.exception.OtimizacaoException;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.MatrizDeslocamento;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class OsrmTableService {

    private final OsrmClient client;
    private final OsrmProperties properties;

    public MatrizDeslocamento consultar(List<CoordenadaGeografica> coordenadas) {
        if (!properties.habilitado()) {
            throw new OtimizacaoException(HttpStatus.SERVICE_UNAVAILABLE, "Integração OSRM desabilitada. Configure OSRM_BASE_URL e OSRM_ENABLED.");
        }
        if (coordenadas.size() < 2 || coordenadas.size() > properties.maxDestinos() + 1
                || coordenadas.stream().anyMatch(coordenada -> coordenada == null || !coordenada.valida())) {
            throw new OtimizacaoException(HttpStatus.UNPROCESSABLE_CONTENT, "Quantidade de destinos ou coordenadas inválidas para o OSRM.");
        }
        int tamanho = coordenadas.size();
        double[][] tempos = new double[tamanho][tamanho];
        double[][] distancias = new double[tamanho][tamanho];
        int bloco = tamanho <= properties.maxCoordenadasPorConsulta()
                ? tamanho : properties.maxCoordenadasPorConsulta() / 2;
        try {
            for (int linha = 0; linha < tamanho; linha += bloco) {
                var origens = IntStream.range(linha, Math.min(linha + bloco, tamanho)).boxed().toList();
                for (int coluna = 0; coluna < tamanho; coluna += bloco) {
                    var destinos = IntStream.range(coluna, Math.min(coluna + bloco, tamanho)).boxed().toList();
                    preencherBloco(coordenadas, origens, destinos, tempos, distancias);
                }
            }
            return new MatrizDeslocamento(tempos, distancias);
        } catch (OsrmException exception) {
            throw new OtimizacaoException(exception.getStatus(), exception.getMessage());
        } catch (IllegalArgumentException exception) {
            throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM retornou custos inválidos.");
        }
    }

    private void preencherBloco(List<CoordenadaGeografica> coordenadas, List<Integer> origens, List<Integer> destinos,
                                double[][] tempos, double[][] distancias) {
        var indices = new ArrayList<>(origens);
        destinos.stream().filter(indice -> !indices.contains(indice)).forEach(indices::add);
        String pontos = indices.stream().map(coordenadas::get)
                .map(coordenada -> coordenada.longitude() + "," + coordenada.latitude()).collect(Collectors.joining(";"));
        var uri = UriComponentsBuilder.fromUri(properties.urlBase()).pathSegment("table", "v1", properties.perfil(), pontos)
                .queryParam("annotations", "duration,distance")
                .queryParam("sources", indicesLocais(indices, origens))
                .queryParam("destinations", indicesLocais(indices, destinos));
        var resposta = client.consultar(uri.build().encode().toUri(), OsrmTableResponse.class);
        validarResposta(resposta, origens.size(), destinos.size());
        for (int linha = 0; linha < origens.size(); linha++) {
            for (int coluna = 0; coluna < destinos.size(); coluna++) {
                tempos[origens.get(linha)][destinos.get(coluna)] = resposta.durations()[linha][coluna];
                distancias[origens.get(linha)][destinos.get(coluna)] = resposta.distances()[linha][coluna];
            }
        }
    }

    private String indicesLocais(List<Integer> indices, List<Integer> selecionados) {
        return selecionados.stream().map(indice -> Integer.toString(indices.indexOf(indice))).collect(Collectors.joining(";"));
    }

    private void validarResposta(OsrmTableResponse resposta, int linhas, int colunas) {
        if (resposta == null || !"Ok".equals(resposta.code())
                || (resposta.celulasEstimadas() != null && !resposta.celulasEstimadas().isEmpty())) {
            throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM não retornou uma matriz calculada integralmente pelas vias.");
        }
        validarMatriz(resposta.durations(), linhas, colunas);
        validarMatriz(resposta.distances(), linhas, colunas);
    }

    private void validarMatriz(Double[][] valores, int linhas, int colunas) {
        if (valores == null || valores.length != linhas) {
            throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM retornou uma matriz incompleta.");
        }
        for (Double[] linha : valores) {
            if (linha == null || linha.length != colunas) {
                throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM retornou uma matriz incompleta.");
            }
            for (Double valor : linha) {
                if (valor == null) {
                    throw new OtimizacaoException(HttpStatus.UNPROCESSABLE_CONTENT,
                            "Há pontos sem conexão pelas vias. Revise as coordenadas antes de otimizar.");
                }
                if (!Double.isFinite(valor) || valor < 0) {
                    throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM retornou custos inválidos.");
                }
            }
        }
    }
}
