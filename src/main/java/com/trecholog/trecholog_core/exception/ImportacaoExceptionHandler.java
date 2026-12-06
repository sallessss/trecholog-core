package com.trecholog.trecholog_core.exception;

import com.trecholog.trecholog_core.dto.ErroImportacaoResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.List;

@RestControllerAdvice
public class ImportacaoExceptionHandler {

    @ExceptionHandler(ImportacaoException.class)
    public ResponseEntity<ErroImportacaoResponse> tratarImportacao(ImportacaoException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new ErroImportacaoResponse(exception.getMessage(), exception.getProblemas()));
    }

    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErroImportacaoResponse> tratarParametros(Exception exception) {
        return erro(HttpStatus.BAD_REQUEST,
                "Envie o arquivo no campo 'arquivo' e um UUID válido no campo 'usuarioId'; 'nome' é opcional.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErroImportacaoResponse> tratarTamanho() {
        return erro(HttpStatus.CONTENT_TOO_LARGE, "O arquivo deve ter no máximo 10 MB.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErroImportacaoResponse> tratarFormatoHttp() {
        return erro(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Envie o arquivo usando multipart/form-data.");
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErroImportacaoResponse> tratarPersistencia() {
        return erro(HttpStatus.INTERNAL_SERVER_ERROR,
                "Não foi possível concluir a persistência. A importação foi cancelada integralmente.");
    }

    private ResponseEntity<ErroImportacaoResponse> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(new ErroImportacaoResponse(mensagem, List.of()));
    }
}
