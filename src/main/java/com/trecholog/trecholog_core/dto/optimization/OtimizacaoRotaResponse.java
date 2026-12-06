package com.trecholog.trecholog_core.dto.optimization;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OtimizacaoRotaResponse(UUID rotaId, Double latitudeOrigem, Double longitudeOrigem,
                                    Double distanciaEstimadaMetros, Double duracaoEstimadaSegundos,
                                    boolean comparacaoDisponivel, Double distanciaOriginalMetros,
                                    Double duracaoOriginalSegundos, Double economiaTempoSegundos,
                                    Instant dataOtimizacao, String provedor, String perfil,
                                    boolean limiteIteracoesAtingido, String atribuicao,
                                    List<ParadaOtimizadaResponse> paradas) {
}
