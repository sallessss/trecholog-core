package com.trecholog.trecholog_core.exception;

import com.trecholog.trecholog_core.controller.ParadaExecucaoController;
import com.trecholog.trecholog_core.controller.RotaExecucaoController;
import com.trecholog.trecholog_core.dto.ErroExecucaoResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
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

@RestControllerAdvice(assignableTypes = {RotaExecucaoController.class, ParadaExecucaoController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ExecucaoExceptionHandler {

    @ExceptionHandler(ExecucaoException.class)
    public ResponseEntity<ErroExecucaoResponse> tratarExecucao(ExecucaoException exception) {
        return erro(exception.getStatus(), exception.getMessage());
    }

    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ErroExecucaoResponse> tratarParametros() {
        return erro(HttpStatus.BAD_REQUEST, "Informe UUIDs válidos e usuarioId. Para não realização, informe um motivo com até 1000 caracteres.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErroExecucaoResponse> tratarFormato() {
        return erro(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Envie o corpo da solicitação em JSON.");
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<ErroExecucaoResponse> tratarConcorrencia() {
        return erro(HttpStatus.CONFLICT, "A rota foi alterada simultaneamente. Consulte o progresso e repita a operação.");
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErroExecucaoResponse> tratarPersistencia() {
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível gravar a operação. Nenhuma alteração parcial foi salva.");
    }

    private ResponseEntity<ErroExecucaoResponse> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(new ErroExecucaoResponse(mensagem));
    }
}
