package com.trecholog.trecholog_core.exception;

import org.springframework.http.HttpStatus;

public class AgrupamentoException extends AplicacaoException {

    public AgrupamentoException(HttpStatus status, String mensagem) {
        super(status, mensagem);
    }
}
