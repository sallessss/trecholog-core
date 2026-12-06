package com.trecholog.trecholog_core.exception;

import com.trecholog.trecholog_core.controller.OtimizacaoRotaController;
import com.trecholog.trecholog_core.dto.ErroOtimizacaoResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = OtimizacaoRotaController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class OtimizacaoExceptionHandler {

    @ExceptionHandler(OtimizacaoException.class)
    public ResponseEntity<ErroOtimizacaoResponse> tratarOtimizacao(OtimizacaoException exception) {
        return erro(exception.getStatus(), exception.getMessage());
    }

    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErroOtimizacaoResponse> tratarParametros() {
        return erro(HttpStatus.BAD_REQUEST, "Informe UUIDs válidos, usuarioId, latitudeOrigem entre -90 e 90 e longitudeOrigem entre -180 e 180.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErroOtimizacaoResponse> tratarFormato() {
        return erro(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Envie usuarioId, latitudeOrigem e longitudeOrigem em JSON.");
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<ErroOtimizacaoResponse> tratarConcorrencia() {
        return erro(HttpStatus.CONFLICT, "A rota foi alterada durante o cálculo. Repita a otimização.");
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErroOtimizacaoResponse> tratarPersistencia() {
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível gravar a otimização. Nenhum resultado parcial foi salvo.");
    }

    private ResponseEntity<ErroOtimizacaoResponse> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(new ErroOtimizacaoResponse(mensagem));
    }
}
