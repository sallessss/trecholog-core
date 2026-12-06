package com.trecholog.trecholog_core.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record NaoRealizacaoParadaRequest(@NotNull UUID usuarioId, @NotBlank @Size(max = 1000) String motivo) {
}
