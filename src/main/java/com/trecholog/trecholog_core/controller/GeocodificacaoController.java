package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.geocoding.GeocodificacaoRotaResponse;
import com.trecholog.trecholog_core.service.GeocodificacaoService;
import lombok.RequiredArgsConstructor;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/rotas/{id}/geocodificar")
@RequiredArgsConstructor
public class GeocodificacaoController {

    private final GeocodificacaoService geocodificacaoService;

    @PostMapping
    public GeocodificacaoRotaResponse geocodificar(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return geocodificacaoService.geocodificar(id, usuario.getId());
    }
}
