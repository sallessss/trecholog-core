package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.OtimizacaoRotaRequest;
import com.trecholog.trecholog_core.dto.OtimizacaoRotaResponse;
import com.trecholog.trecholog_core.service.OtimizacaoRotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
    public OtimizacaoRotaResponse otimizar(@PathVariable UUID id, @Valid @RequestBody OtimizacaoRotaRequest request) {
        return otimizacaoRotaService.otimizar(id, request);
    }
}
