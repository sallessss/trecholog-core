package com.trecholog.trecholog_core.dto.optimization;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;


public record OtimizacaoRotaRequest(@NotNull(message = "O campo é obrigatório.") @DecimalMin(value = "-90", message = "O valor mínimo é {value}.") @DecimalMax(value = "90", message = "O valor máximo é {value}.") Double latitudeOrigem,
                                   @NotNull(message = "O campo é obrigatório.") @DecimalMin(value = "-180", message = "O valor mínimo é {value}.") @DecimalMax(value = "180", message = "O valor máximo é {value}.") Double longitudeOrigem) {
}
