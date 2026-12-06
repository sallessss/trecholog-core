package com.trecholog.trecholog_core.dto.importing;

import jakarta.validation.constraints.NotNull;
import org.springframework.web.multipart.MultipartFile;


public record ImportacaoRotaRequest(@NotNull(message = "O campo é obrigatório.") MultipartFile arquivo, String nome) {
}
