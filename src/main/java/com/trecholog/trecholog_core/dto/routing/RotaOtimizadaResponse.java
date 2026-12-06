package com.trecholog.trecholog_core.dto.routing;

import com.trecholog.trecholog_core.dto.execution.ParadaExecucaoResponse;
import com.trecholog.trecholog_core.enums.StatusRota;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RotaOtimizadaResponse(UUID rotaId, StatusRota status, Double latitudeOrigem, Double longitudeOrigem,
                                    Double distanciaEstimadaMetros, Double duracaoEstimadaSegundos,
                                    Double distanciaOriginalMetros, Double duracaoOriginalSegundos,
                                    Instant dataOtimizacao, List<ParadaExecucaoResponse> paradas,
                                    TrajetoRotaResponse trajeto, String erroTrajeto) {
}
