package com.trecholog.trecholog_core.dto;

import jakarta.validation.constraints.NotNull;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public record ImportacaoRotaRequest(@NotNull MultipartFile arquivo, @NotNull UUID usuarioId, String nome) {
}
