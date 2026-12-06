package com.trecholog.trecholog_core.exception;

import org.springframework.http.HttpStatus;

public class GeocodificacaoException extends RuntimeException {

    private final HttpStatus status;

    public GeocodificacaoException(HttpStatus status, String mensagem) {
        super(mensagem);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
