package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.ExecucaoRotaRequest;
import com.trecholog.trecholog_core.dto.NaoRealizacaoParadaRequest;
import com.trecholog.trecholog_core.dto.ProgressoRotaResponse;
import com.trecholog.trecholog_core.service.ExecucaoRotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
    public ProgressoRotaResponse concluir(@PathVariable UUID id, @Valid @RequestBody ExecucaoRotaRequest request) {
        return execucaoRotaService.concluir(id, request.usuarioId());
    }

    @PatchMapping("/nao-realizada")
    public ProgressoRotaResponse naoRealizada(@PathVariable UUID id, @Valid @RequestBody NaoRealizacaoParadaRequest request) {
        return execucaoRotaService.naoRealizar(id, request.usuarioId(), request.motivo());
    }
}
