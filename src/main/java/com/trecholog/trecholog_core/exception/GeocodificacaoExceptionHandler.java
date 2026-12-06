package com.trecholog.trecholog_core.exception;

import com.trecholog.trecholog_core.controller.GeocodificacaoController;
import com.trecholog.trecholog_core.dto.ErroGeocodificacaoResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = GeocodificacaoController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GeocodificacaoExceptionHandler {

    @ExceptionHandler(GeocodificacaoException.class)
    public ResponseEntity<ErroGeocodificacaoResponse> tratarGeocodificacao(GeocodificacaoException exception) {
        return erro(exception.getStatus(), exception.getMessage());
    }

    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErroGeocodificacaoResponse> tratarParametros() {
        return erro(HttpStatus.BAD_REQUEST, "Informe UUIDs válidos para a rota e o usuário. O campo 'usuarioId' é obrigatório.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErroGeocodificacaoResponse> tratarFormato() {
        return erro(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Envie a solicitação de geocodificação em JSON com o campo 'usuarioId'.");
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErroGeocodificacaoResponse> tratarPersistencia() {
        return erro(HttpStatus.INTERNAL_SERVER_ERROR,
                "Não foi possível gravar o resultado. Resultados anteriores já concluídos foram preservados; repita a operação.");
    }

    private ResponseEntity<ErroGeocodificacaoResponse> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(new ErroGeocodificacaoResponse(mensagem));
    }
}
