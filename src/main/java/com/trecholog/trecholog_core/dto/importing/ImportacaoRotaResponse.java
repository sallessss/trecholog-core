package com.trecholog.trecholog_core.dto.importing;

import java.util.List;
import java.util.UUID;

public record ImportacaoRotaResponse(UUID rotaId, String nome, String identificadorOriginal, int quantidadeEncomendas, List<ProblemaImportacaoResponse> avisos) {
}
