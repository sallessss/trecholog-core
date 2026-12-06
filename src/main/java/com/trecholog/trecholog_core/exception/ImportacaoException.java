package com.trecholog.trecholog_core.exception;

import com.trecholog.trecholog_core.dto.importing.ProblemaImportacaoResponse;
import org.springframework.http.HttpStatus;

import java.util.List;

public class ImportacaoException extends AplicacaoException {

    private final List<ProblemaImportacaoResponse> problemas;

    public ImportacaoException(HttpStatus status, String mensagem, List<ProblemaImportacaoResponse> problemas) {
        super(status, mensagem);
        this.problemas = List.copyOf(problemas);
    }

    public List<ProblemaImportacaoResponse> getProblemas() {
        return problemas;
    }

    public static ImportacaoException arquivoInvalido(String mensagem) {
        return new ImportacaoException(HttpStatus.BAD_REQUEST, mensagem, List.of());
    }
}
