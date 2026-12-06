package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.auth.CadastroUsuarioRequest;
import com.trecholog.trecholog_core.dto.auth.CsrfResponse;
import com.trecholog.trecholog_core.dto.auth.LoginRequest;
import com.trecholog.trecholog_core.dto.auth.UsuarioResponse;
import com.trecholog.trecholog_core.mapper.UsuarioMapper;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import com.trecholog.trecholog_core.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticação", description = "Sessão HTTP e proteção CSRF. Obtenha um novo token após login ou logout.")
public class AutenticacaoController {

    private final AuthService authService;

    @GetMapping("/csrf")
    @Operation(summary = "Obtém o token CSRF e emite o cookie XSRF-TOKEN")
    public CsrfResponse csrf(HttpServletRequest request) {
        return authService.csrf(request);
    }

    @PostMapping("/cadastrar")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra uma conta com senha de 12 caracteres ou mais, até 72 bytes UTF-8")
    public UsuarioResponse cadastrar(@Valid @RequestBody CadastroUsuarioRequest request) {
        return authService.cadastrar(request);
    }

    @PostMapping("/entrar")
    @Operation(summary = "Autentica e inicia a sessão; obtenha um novo token CSRF após esta chamada")
    public UsuarioResponse entrar(@Valid @RequestBody LoginRequest dados, HttpServletRequest request, HttpServletResponse response) {
        return authService.entrar(dados, request, response);
    }

    @GetMapping("/me")
    @Operation(summary = "Consulta a conta autenticada")
    public UsuarioResponse consultar(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return UsuarioMapper.paraResponse(usuario);
    }

    @PostMapping("/sair")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Encerra a sessão e remove os cookies de autenticação e CSRF")
    public void sair(HttpServletRequest request, HttpServletResponse response) {
        authService.sair(request, response);
    }
}
