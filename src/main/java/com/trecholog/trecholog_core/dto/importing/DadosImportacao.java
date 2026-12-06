package com.trecholog.trecholog_core.dto.importing;

import java.util.List;

public record DadosImportacao(String identificadorOriginal, List<LinhaImportacao> linhas, List<ProblemaImportacaoResponse> avisos) {
}
