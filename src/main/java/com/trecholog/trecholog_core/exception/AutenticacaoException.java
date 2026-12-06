package com.trecholog.trecholog_core.exception;

import org.springframework.http.HttpStatus;

public class AutenticacaoException extends AplicacaoException {

    public AutenticacaoException(HttpStatus status, String mensagem) {
        super(status, mensagem);
    }
}
