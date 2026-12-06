package com.trecholog.trecholog_core.dto.error;

import com.trecholog.trecholog_core.dto.importing.ProblemaImportacaoResponse;
import java.time.Instant;
import java.util.List;

public record ErroApiResponse(Instant data, int status, String mensagem, String caminho, String requisicaoId,
                              List<CampoErroResponse> campos, List<ProblemaImportacaoResponse> erros) {
}
