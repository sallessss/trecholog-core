package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.NominatimProperties;
import com.trecholog.trecholog_core.dto.geocoding.ConsultaGeocodificacao;
import com.trecholog.trecholog_core.util.ChaveGeocodificacaoUtil;
import com.trecholog.trecholog_core.dto.geocoding.DestinoGeocodificacaoSnapshot;
import com.trecholog.trecholog_core.dto.geocoding.GeocodificacaoDestinoResponse;
import com.trecholog.trecholog_core.dto.geocoding.GeocodificacaoRotaResponse;
import com.trecholog.trecholog_core.dto.geocoding.ResultadoGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GeocodificacaoService {

    private final PersistenciaGeocodificacaoService persistenciaGeocodificacaoService;
    private final NominatimService nominatimService;
    private final NominatimProperties properties;

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public synchronized GeocodificacaoRotaResponse geocodificar(UUID rotaId, UUID usuarioId) {
        var snapshots = persistenciaGeocodificacaoService.preparar(rotaId, usuarioId);
        List<GeocodificacaoDestinoResponse> respostas = new ArrayList<>();
        boolean interromperConsultas = false;
        for (var snapshot : snapshots) {
            ResultadoGeocodificacao resultado = resolver(snapshot, interromperConsultas);
            interromperConsultas |= resultado.status() == StatusGeocodificacao.FALHA;
            respostas.add(persistenciaGeocodificacaoService.persistir(usuarioId, snapshot, resultado));
        }
        long semCoordenadas = respostas.stream().filter(GeocodificacaoDestinoResponse::necessitaCorrecao).count();
        return new GeocodificacaoRotaResponse(rotaId, respostas.size(), respostas.size() - semCoordenadas,
                semCoordenadas, List.copyOf(respostas));
    }

    private ResultadoGeocodificacao resolver(DestinoGeocodificacaoSnapshot snapshot, boolean interromperConsultas) {
        var originais = snapshot.coordenadasOriginais();
        if (!originais.isEmpty()) {
            for (int primeiro = 0; primeiro < originais.size(); primeiro++) {
                for (int segundo = primeiro + 1; segundo < originais.size(); segundo++) {
                    if (originais.get(primeiro).distanciaMetros(originais.get(segundo)) > 30) {
                        return new ResultadoGeocodificacao(StatusGeocodificacao.REVISAO_NECESSARIA, null,
                                "Coordenadas originais conflitantes no mesmo destino. Revise o agrupamento.", Instant.now(), null, null);
                    }
                }
            }
            return new ResultadoGeocodificacao(StatusGeocodificacao.COORDENADAS_ORIGINAIS,
                    originais.getFirst(), null, Instant.now(), null, null);
        }
        var atual = snapshot.resultadoAtual();
        if (atual.coordenada() != null) {
            return atual.status() == StatusGeocodificacao.GEOCODIFICADO ? atual
                    : new ResultadoGeocodificacao(StatusGeocodificacao.COORDENADAS_EXISTENTES, atual.coordenada(),
                            null, Instant.now(), null, null);
        }
        if (!consultaCompleta(snapshot.consulta())) {
            return new ResultadoGeocodificacao(StatusGeocodificacao.REVISAO_NECESSARIA, null,
                    "Endereço insuficiente para geocodificar com segurança o imóvel. Revise logradouro, número e localização.",
                    Instant.now(), null, null);
        }
        String provedor = properties.provedor();
        String chave = provedor == null ? null : ChaveGeocodificacaoUtil.gerar(snapshot.consulta(), provedor);
        if (chave != null) {
            var cache = persistenciaGeocodificacaoService.buscarCache(chave).filter(this::cacheValido);
            if (cache.isPresent()) {
                return cache.get();
            }
        }
        if (interromperConsultas) {
            return new ResultadoGeocodificacao(StatusGeocodificacao.FALHA, null,
                    "Consultas externas interrompidas após falha do provedor. Repita a operação posteriormente.",
                    Instant.now(), provedor, chave);
        }
        return nominatimService.consultar(snapshot.consulta());
    }

    private boolean consultaCompleta(ConsultaGeocodificacao consulta) {
        return !consulta.logradouro().isBlank() && !consulta.numero().isBlank() && !consulta.cidade().isBlank()
                && !consulta.logradouro().matches("rua|avenida|travessa|estrada|alameda|rodovia|praca")
                && (consulta.cep().matches("\\d{8}") || !consulta.estado().isBlank());
    }

    private boolean cacheValido(ResultadoGeocodificacao resultado) {
        if (resultado.status() == StatusGeocodificacao.GEOCODIFICADO) {
            return resultado.coordenada() != null;
        }
        Duration duracao = resultado.status() == StatusGeocodificacao.FALHA
                ? properties.cacheFalhas() : properties.cacheSemResultado();
        return resultado.dataConsulta() != null && !duracao.isZero()
                && resultado.dataConsulta().isAfter(Instant.now().minus(duracao));
    }
}
