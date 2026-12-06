package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.GeocodificacaoRotaRequest;
import com.trecholog.trecholog_core.dto.GeocodificacaoRotaResponse;
import com.trecholog.trecholog_core.service.GeocodificacaoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/rotas/{id}/geocodificar")
@RequiredArgsConstructor
public class GeocodificacaoController {

    private final GeocodificacaoService geocodificacaoService;

    @PostMapping
    public GeocodificacaoRotaResponse geocodificar(@PathVariable UUID id, @Valid @RequestBody GeocodificacaoRotaRequest request) {
        return geocodificacaoService.geocodificar(id, request.usuarioId());
    }
}
