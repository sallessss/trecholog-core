package com.trecholog.trecholog_core.exception;

import com.trecholog.trecholog_core.dto.error.CampoErroResponse;
import com.trecholog.trecholog_core.dto.error.ErroApiResponse;
import com.trecholog.trecholog_core.dto.importing.ProblemaImportacaoResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AplicacaoException.class)
    public ResponseEntity<ErroApiResponse> tratarAplicacao(AplicacaoException exception, HttpServletRequest request) {
        var problemas = exception instanceof ImportacaoException importacao ? importacao.getProblemas() : List.<ProblemaImportacaoResponse>of();
        return erro(exception.getStatus(), exception.getMessage(), request, List.of(), problemas);
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<ErroApiResponse> tratarValidacao(BindException exception, HttpServletRequest request) {
        var campos = exception.getBindingResult().getFieldErrors().stream()
                .map(campo -> new CampoErroResponse(campo.getField(),
                        campo.isBindingFailure() ? "Formato de campo inválido." : campo.getDefaultMessage())).toList();
        return erro(HttpStatus.BAD_REQUEST, "Verifique os campos informados.", request, campos, List.of());
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class, MissingServletRequestPartException.class,
            HandlerMethodValidationException.class, ConstraintViolationException.class})
    public ResponseEntity<ErroApiResponse> tratarParametros(Exception exception, HttpServletRequest request) {
        return erro(HttpStatus.BAD_REQUEST, "Parâmetros ausentes, inválidos ou corpo JSON incompatível com o contrato.", request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErroApiResponse> tratarAutenticacao(HttpServletRequest request) {
        return erro(HttpStatus.UNAUTHORIZED, "Email ou senha inválidos.", request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErroApiResponse> tratarTamanho(HttpServletRequest request) {
        return erro(HttpStatus.CONTENT_TOO_LARGE, "O arquivo deve ter no máximo 10 MB.", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErroApiResponse> tratarFormato(HttpServletRequest request) {
        return erro(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Content-Type incompatível com o endpoint.", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErroApiResponse> tratarMetodo(HttpServletRequest request) {
        return erro(HttpStatus.METHOD_NOT_ALLOWED, "Método HTTP não permitido para este endpoint.", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErroApiResponse> tratarCaminho(HttpServletRequest request) {
        return erro(HttpStatus.NOT_FOUND, "Recurso não encontrado.", request);
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<ErroApiResponse> tratarConcorrencia(HttpServletRequest request) {
        return erro(HttpStatus.CONFLICT, "O recurso foi alterado simultaneamente. Consulte o estado atual e repita a operação.", request);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErroApiResponse> tratarPersistencia(DataAccessException exception, HttpServletRequest request) {
        log.error("Falha de persistência: {}.", exception.getClass().getSimpleName());
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível concluir a operação. Consulte o estado atual antes de repetir.", request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErroApiResponse> tratarStatus(ResponseStatusException exception, HttpServletRequest request) {
        HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
        return erro(status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status, "Não foi possível processar a solicitação.", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroApiResponse> tratarInesperado(Exception exception, HttpServletRequest request) {
        log.error("Falha não tratada em {}: {}.", request.getRequestURI(), exception.getClass().getSimpleName());
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "Ocorreu uma falha interna. Informe o identificador da requisição ao suporte.", request);
    }

    private ResponseEntity<ErroApiResponse> erro(HttpStatus status, String mensagem, HttpServletRequest request) {
        return erro(status, mensagem, request, List.of(), List.of());
    }

    private ResponseEntity<ErroApiResponse> erro(HttpStatus status, String mensagem, HttpServletRequest request,
                                                 List<CampoErroResponse> campos, List<ProblemaImportacaoResponse> problemas) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(new ErroApiResponse(Instant.now(), status.value(), mensagem, request.getRequestURI(),
                        MDC.get("requisicaoId"), campos, problemas));
    }
}
