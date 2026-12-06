package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.execution.NaoRealizacaoParadaRequest;
import com.trecholog.trecholog_core.dto.execution.ProgressoRotaResponse;
import com.trecholog.trecholog_core.service.ExecucaoRotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
@RequestMapping("/api/paradas/{id}")
@RequiredArgsConstructor
public class ParadaExecucaoController {

    private final ExecucaoRotaService execucaoRotaService;

    @PatchMapping("/concluir")
    public ProgressoRotaResponse concluir(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return execucaoRotaService.concluir(id, usuario.getId());
    }

    @PatchMapping("/nao-realizada")
    public ProgressoRotaResponse naoRealizada(@PathVariable UUID id, @Valid @RequestBody NaoRealizacaoParadaRequest request, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return execucaoRotaService.naoRealizar(id, usuario.getId(), request.motivo());
    }
}
