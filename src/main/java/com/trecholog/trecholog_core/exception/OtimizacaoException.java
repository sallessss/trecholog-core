package com.trecholog.trecholog_core.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class OtimizacaoException extends RuntimeException {

    private final HttpStatus status;

    public OtimizacaoException(HttpStatus status, String mensagem) {
        super(mensagem);
        this.status = status;
    }
}
