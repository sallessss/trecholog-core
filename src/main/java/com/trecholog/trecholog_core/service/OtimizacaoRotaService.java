package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.OsrmProperties;
import com.trecholog.trecholog_core.dto.optimization.OtimizacaoRotaRequest;
import com.trecholog.trecholog_core.dto.optimization.OtimizacaoRotaResponse;
import com.trecholog.trecholog_core.dto.optimization.ResultadoOtimizacao;
import com.trecholog.trecholog_core.exception.OtimizacaoException;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OtimizacaoRotaService {

    private final PersistenciaOtimizacaoService persistenciaOtimizacaoService;
    private final OsrmTableService osrmTableService;
    private final AlgoritmoOtimizacaoService algoritmoOtimizacaoService;
    private final OsrmProperties properties;

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public OtimizacaoRotaResponse otimizar(UUID rotaId, UUID usuarioId, OtimizacaoRotaRequest request) {
        var origem = CoordenadaGeografica.de(request.latitudeOrigem(), request.longitudeOrigem()).orElseThrow(() ->
                new OtimizacaoException(HttpStatus.BAD_REQUEST, "Informe latitude entre -90 e 90 e longitude entre -180 e 180."));
        var snapshot = persistenciaOtimizacaoService.preparar(rotaId, usuarioId);

        if (snapshot.destinos().size() > properties.maxDestinos()) {
            throw new OtimizacaoException(HttpStatus.UNPROCESSABLE_CONTENT, "A rota excede o limite configurado de " + properties.maxDestinos() + " destinos por otimização.");
        }

        var coordenadas = new ArrayList<CoordenadaGeografica>();
        coordenadas.add(origem);
        snapshot.destinos().forEach(destino -> coordenadas.add(destino.coordenada()));
        var matriz = osrmTableService.consultar(coordenadas);
        ResultadoOtimizacao resultado;

        try {
            resultado = algoritmoOtimizacaoService.calcular(snapshot.destinos(), matriz, properties.maxIteracoesMelhoria());
        } catch (IllegalArgumentException exception) {
            throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "A matriz do OSRM contém custos inválidos para o cálculo.");
        }

        return persistenciaOtimizacaoService.persistir(usuarioId, snapshot, origem, resultado, matriz, properties.provedor(), properties.perfil());
    }
}
