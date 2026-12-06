package com.trecholog.trecholog_core.security;

import lombok.Getter;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Getter
public class UsuarioAutenticado implements UserDetails, CredentialsContainer {

    private static final long serialVersionUID = 1L;
    private final UUID id;
    private final String nome;
    private final String email;
    private final Instant dataCadastro;
    private String senha;

    public UsuarioAutenticado(UUID id, String nome, String email, Instant dataCadastro, String senha) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.dataCadastro = dataCadastro;
        this.senha = senha;
    }

    @Override
    public String getUsername() { return email; }

    @Override
    public String getPassword() { return senha; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USUARIO"));
    }

    @Override
    public void eraseCredentials() { senha = null; }
}
