package com.trecholog.trecholog_core.dto.auth;

import java.time.Instant;
import java.util.UUID;

public record UsuarioResponse(UUID id, String nome, String email, Instant dataCadastro) {
}
