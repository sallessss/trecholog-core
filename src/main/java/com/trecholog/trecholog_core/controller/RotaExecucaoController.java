package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.ExecucaoRotaRequest;
import com.trecholog.trecholog_core.dto.ProgressoRotaResponse;
import com.trecholog.trecholog_core.dto.RotaOtimizadaResponse;
import com.trecholog.trecholog_core.service.ExecucaoRotaService;
import com.trecholog.trecholog_core.service.RoteamentoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
@RequestMapping("/api/rotas/{id}")
@RequiredArgsConstructor
public class RotaExecucaoController {

    private final ExecucaoRotaService execucaoRotaService;
    private final RoteamentoService roteamentoService;

    @GetMapping("/otimizada")
    public RotaOtimizadaResponse consultarOtimizada(@PathVariable UUID id, @RequestParam UUID usuarioId) {
        return roteamentoService.consultar(id, usuarioId);
    }

    @PostMapping("/iniciar")
    public ProgressoRotaResponse iniciar(@PathVariable UUID id, @Valid @RequestBody ExecucaoRotaRequest request) {
        return execucaoRotaService.iniciar(id, request.usuarioId());
    }

    @GetMapping("/progresso")
    public ProgressoRotaResponse progresso(@PathVariable UUID id, @RequestParam UUID usuarioId) {
        return execucaoRotaService.consultarProgresso(id, usuarioId);
    }
}
