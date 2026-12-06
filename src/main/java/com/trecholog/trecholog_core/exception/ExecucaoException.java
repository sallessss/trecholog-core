package com.trecholog.trecholog_core.exception;

import org.springframework.http.HttpStatus;

public class ExecucaoException extends AplicacaoException {

    public ExecucaoException(HttpStatus status, String mensagem) {
        super(status, mensagem);
    }
}
