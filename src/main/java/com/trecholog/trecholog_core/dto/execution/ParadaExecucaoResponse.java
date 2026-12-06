package com.trecholog.trecholog_core.dto.execution;

import com.trecholog.trecholog_core.enums.StatusDestinoFisico;
import java.util.UUID;

public record ParadaExecucaoResponse(UUID id, Integer ordemOtimizada, Integer ordemOriginal,
                                     String endereco, String logradouro, String numero, String complemento,
                                     Double latitude, Double longitude, StatusDestinoFisico status,
                                     String motivoNaoRealizacao, int quantidadeEncomendas, String linkNavegacao) {
}
