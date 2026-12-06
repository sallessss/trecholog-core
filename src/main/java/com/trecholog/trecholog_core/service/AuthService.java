package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.auth.CadastroUsuarioRequest;
import com.trecholog.trecholog_core.dto.auth.CsrfResponse;
import com.trecholog.trecholog_core.dto.auth.LoginRequest;
import com.trecholog.trecholog_core.dto.auth.UsuarioResponse;
import com.trecholog.trecholog_core.exception.AutenticacaoException;
import com.trecholog.trecholog_core.mapper.UsuarioMapper;
import com.trecholog.trecholog_core.model.Usuario;
import com.trecholog.trecholog_core.repository.UsuarioRepository;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.DeferredCsrfToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityContextRepository securityContextRepository;
    private final LogoutHandler logoutHandler;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UsuarioResponse cadastrar(CadastroUsuarioRequest request) {
        String nome = request.nome().strip();
        String email = request.email().strip().toLowerCase(Locale.ROOT);

        if (nome.isBlank() || nome.chars().anyMatch(Character::isISOControl) || email.chars().anyMatch(Character::isISOControl)
                || request.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AutenticacaoException(HttpStatus.BAD_REQUEST, "Nome e email não podem conter caracteres de controle; a senha deve ter até 72 bytes em UTF-8.");
        }

        if (usuarioRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new AutenticacaoException(HttpStatus.CONFLICT, "Já existe uma conta com este email.");
        }

        Usuario usuario = new Usuario();
        usuario.setNome(nome);
        usuario.setEmail(email);
        usuario.setSenha(passwordEncoder.encode(request.senha()));

        try {
            usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException exception) {
            throw new AutenticacaoException(HttpStatus.CONFLICT, "Não foi possível cadastrar esta conta. Verifique se o email já está em uso.");
        }

        return UsuarioMapper.paraResponse(usuario);
    }

    public UsuarioResponse entrar(LoginRequest dados, HttpServletRequest request, HttpServletResponse response) {
        if (dados.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Credenciais inválidas.");
        }

        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(dados.email().strip().toLowerCase(Locale.ROOT), dados.senha()));
        sessionAuthenticationStrategy.onAuthentication(authentication, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return UsuarioMapper.paraResponse((UsuarioAutenticado) authentication.getPrincipal());
    }

    public void sair(HttpServletRequest request, HttpServletResponse response) {
        logoutHandler.logout(request, response, SecurityContextHolder.getContext().getAuthentication());
    }

    public CsrfResponse csrf(HttpServletRequest request) {
        var deferred = (DeferredCsrfToken) request.getAttribute(DeferredCsrfToken.class.getName());
        var token = deferred.get();
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }
}
