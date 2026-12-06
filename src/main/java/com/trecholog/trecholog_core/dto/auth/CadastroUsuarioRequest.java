package com.trecholog.trecholog_core.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroUsuarioRequest(@NotBlank(message = "O campo não pode ficar vazio.") @Size(max = 255, message = "O campo deve ter até {max} caracteres.") String nome,
                                      @NotBlank(message = "O campo não pode ficar vazio.") @Email(message = "Informe um email válido.") @Size(max = 254, message = "O campo deve ter até {max} caracteres.") String email,
                                      @NotBlank(message = "O campo não pode ficar vazio.") @Size(min = 12, max = 72, message = "O tamanho deve estar entre {min} e {max} caracteres.")
                                      @Schema(accessMode = Schema.AccessMode.WRITE_ONLY, format = "password") String senha) {
}
