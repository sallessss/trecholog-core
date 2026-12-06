package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.routing.RotaOtimizadaResponse;
import com.trecholog.trecholog_core.exception.OsrmException;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RoteamentoService {

    private final PersistenciaRoteamentoService persistenciaRoteamentoService;
    private final OsrmRouteService osrmRouteService;

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public RotaOtimizadaResponse consultar(UUID rotaId, UUID usuarioId) {
        var consulta = persistenciaRoteamentoService.consultar(rotaId, usuarioId, null);

        if (consulta.resposta().trajeto() != null) {
            return consulta.resposta();
        }

        var coordenadas = new ArrayList<CoordenadaGeografica>();
        coordenadas.add(consulta.snapshot().origem());
        consulta.snapshot().pontos().forEach(ponto -> coordenadas.add(ponto.coordenada()));

        try {
            var trajeto = osrmRouteService.consultar(coordenadas, consulta.snapshot().perfil());
            return persistenciaRoteamentoService.persistir(usuarioId, consulta.snapshot(), trajeto);
        } catch (OsrmException exception) {
            return persistenciaRoteamentoService.consultar(rotaId, usuarioId, exception.getMessage()).resposta();
        }
    }
}
