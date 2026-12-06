package com.trecholog.trecholog_core.dto;

import java.util.List;

public record ErroImportacaoResponse(String mensagem, List<ProblemaImportacaoResponse> erros) {
}
