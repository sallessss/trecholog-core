package com.trecholog.trecholog_core.exception;

import org.springframework.http.HttpStatus;

public class OsrmException extends AplicacaoException {

    public OsrmException(HttpStatus status, String mensagem) {
        super(status, mensagem);
    }
}
