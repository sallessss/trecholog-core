package com.trecholog.trecholog_core.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record OtimizacaoRotaRequest(@NotNull UUID usuarioId,
                                   @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitudeOrigem,
                                   @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitudeOrigem) {
}
