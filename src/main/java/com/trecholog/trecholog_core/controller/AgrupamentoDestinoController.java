package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.destination.AgrupamentoDestinoResponse;
import com.trecholog.trecholog_core.service.AgrupamentoDestinoService;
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
public class AgrupamentoDestinoController {

    private final AgrupamentoDestinoService agrupamentoDestinoService;

    @PostMapping("/agrupar")
    public AgrupamentoDestinoResponse agrupar(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return agrupamentoDestinoService.agrupar(id, usuario.getId());
    }

    @GetMapping("/destinos")
    public AgrupamentoDestinoResponse consultar(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return agrupamentoDestinoService.consultar(id, usuario.getId());
    }
}
