package com.trecholog.trecholog_core.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AgrupamentoDestinoRequest(@NotNull UUID usuarioId) {
}
