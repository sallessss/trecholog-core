package com.trecholog.trecholog_core.exception;

import com.trecholog.trecholog_core.controller.AgrupamentoDestinoController;
import com.trecholog.trecholog_core.dto.ErroAgrupamentoResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = AgrupamentoDestinoController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AgrupamentoExceptionHandler {

    @ExceptionHandler(AgrupamentoException.class)
    public ResponseEntity<ErroAgrupamentoResponse> tratarAgrupamento(AgrupamentoException exception) {
        return erro(exception.getStatus(), exception.getMessage());
    }

    @ExceptionHandler({BindException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErroAgrupamentoResponse> tratarParametros() {
        return erro(HttpStatus.BAD_REQUEST, "Informe UUIDs válidos para a rota e o usuário. O campo 'usuarioId' é obrigatório.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErroAgrupamentoResponse> tratarFormato() {
        return erro(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Envie o agrupamento em JSON com o campo 'usuarioId'.");
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErroAgrupamentoResponse> tratarPersistencia() {
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível concluir o agrupamento. Nenhuma alteração parcial foi mantida.");
    }

    private ResponseEntity<ErroAgrupamentoResponse> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(new ErroAgrupamentoResponse(mensagem));
    }
}
