package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.dto.auth.UsuarioResponse;
import com.trecholog.trecholog_core.model.Usuario;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;

public final class UsuarioMapper {

    private UsuarioMapper() {
    }

    public static UsuarioResponse paraResponse(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getDataCadastro());
    }

    public static UsuarioResponse paraResponse(UsuarioAutenticado usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getDataCadastro());
    }
}
