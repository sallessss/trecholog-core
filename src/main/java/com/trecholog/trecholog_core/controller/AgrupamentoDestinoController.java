package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.AgrupamentoDestinoRequest;
import com.trecholog.trecholog_core.dto.AgrupamentoDestinoResponse;
import com.trecholog.trecholog_core.service.AgrupamentoDestinoService;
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
public class AgrupamentoDestinoController {

    private final AgrupamentoDestinoService agrupamentoDestinoService;

    @PostMapping("/agrupar")
    public AgrupamentoDestinoResponse agrupar(@PathVariable UUID id, @Valid @RequestBody AgrupamentoDestinoRequest request) {
        return agrupamentoDestinoService.agrupar(id, request.usuarioId());
    }

    @GetMapping("/destinos")
    public AgrupamentoDestinoResponse consultar(@PathVariable UUID id, @RequestParam UUID usuarioId) {
        return agrupamentoDestinoService.consultar(id, usuarioId);
    }
}
