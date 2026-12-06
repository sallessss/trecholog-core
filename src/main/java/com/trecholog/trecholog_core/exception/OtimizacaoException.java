package com.trecholog.trecholog_core.exception;

import org.springframework.http.HttpStatus;

public class OtimizacaoException extends AplicacaoException {

    public OtimizacaoException(HttpStatus status, String mensagem) {
        super(status, mensagem);
    }
}
