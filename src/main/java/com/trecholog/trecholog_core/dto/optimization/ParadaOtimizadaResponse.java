package com.trecholog.trecholog_core.dto.optimization;

import java.util.UUID;

public record ParadaOtimizadaResponse(UUID destinoId, int ordemOtimizada, Integer ordemOriginal,
                                      String logradouro, String numero, Double latitude, Double longitude,
                                      Double tempoEstimadoSegundos) {
}
