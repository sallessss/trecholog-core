package com.trecholog.trecholog_core.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ExecucaoException extends RuntimeException {

    private final HttpStatus status;

    public ExecucaoException(HttpStatus status, String mensagem) {
        super(mensagem);
        this.status = status;
    }
}
