package com.trecholog.trecholog_core.dto.route;

import com.trecholog.trecholog_core.enums.StatusRota;
import java.time.Instant;
import java.util.UUID;

public record RotaResumoResponse(UUID id, String nome, String identificadorOriginal, StatusRota status,
                                 Instant dataCriacao, Instant dataInicio, Instant dataConclusao, Instant dataOtimizacao) {
}
