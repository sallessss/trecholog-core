package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.execution.ProgressoRotaResponse;
import com.trecholog.trecholog_core.dto.routing.RotaOtimizadaResponse;
import com.trecholog.trecholog_core.service.ExecucaoRotaService;
import com.trecholog.trecholog_core.service.RoteamentoService;
import lombok.RequiredArgsConstructor;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
@RequestMapping("/api/rotas/{id}")
@RequiredArgsConstructor
public class RotaExecucaoController {

    private final ExecucaoRotaService execucaoRotaService;
    private final RoteamentoService roteamentoService;

    @GetMapping("/otimizada")
    public RotaOtimizadaResponse consultarOtimizada(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return roteamentoService.consultar(id, usuario.getId());
    }

    @PostMapping("/iniciar")
    public ProgressoRotaResponse iniciar(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return execucaoRotaService.iniciar(id, usuario.getId());
    }

    @GetMapping("/progresso")
    public ProgressoRotaResponse progresso(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return execucaoRotaService.consultarProgresso(id, usuario.getId());
    }
}
