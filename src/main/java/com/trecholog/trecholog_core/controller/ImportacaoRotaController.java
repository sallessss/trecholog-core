package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.importing.ImportacaoRotaRequest;
import com.trecholog.trecholog_core.dto.importing.ImportacaoRotaResponse;
import com.trecholog.trecholog_core.service.ImportacaoRotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rotas")
@RequiredArgsConstructor
public class ImportacaoRotaController {

    private final ImportacaoRotaService importacaoRotaService;

    @PostMapping(value = "/importar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImportacaoRotaResponse importar(@Valid @ModelAttribute ImportacaoRotaRequest request, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return importacaoRotaService.importar(request.arquivo(), usuario.getId(), request.nome());
    }
}
