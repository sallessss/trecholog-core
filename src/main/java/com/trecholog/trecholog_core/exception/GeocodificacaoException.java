package com.trecholog.trecholog_core.exception;

import org.springframework.http.HttpStatus;

public class GeocodificacaoException extends AplicacaoException {

    public GeocodificacaoException(HttpStatus status, String mensagem) {
        super(status, mensagem);
    }
}
