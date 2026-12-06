package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.optimization.OtimizacaoRotaRequest;
import com.trecholog.trecholog_core.dto.optimization.OtimizacaoRotaResponse;
import com.trecholog.trecholog_core.service.OtimizacaoRotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/rotas/{id}/otimizar")
@RequiredArgsConstructor
public class OtimizacaoRotaController {

    private final OtimizacaoRotaService otimizacaoRotaService;

    @PostMapping
    public OtimizacaoRotaResponse otimizar(@PathVariable UUID id, @Valid @RequestBody OtimizacaoRotaRequest request, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return otimizacaoRotaService.otimizar(id, usuario.getId(), request);
    }
}
