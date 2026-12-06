package com.trecholog.trecholog_core.dto.execution;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NaoRealizacaoParadaRequest(@NotBlank(message = "O campo não pode ficar vazio.") @Size(max = 1000, message = "O campo deve ter até {max} caracteres.") String motivo) {
}
