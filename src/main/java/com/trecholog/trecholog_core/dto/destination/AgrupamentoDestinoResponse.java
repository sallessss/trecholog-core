package com.trecholog.trecholog_core.dto.destination;

import java.util.List;
import java.util.UUID;

public record AgrupamentoDestinoResponse(UUID rotaId, int quantidadeEncomendas, int quantidadeDestinos, int quantidadeEncomendasSemDestino, long destinosParaRevisao, List<DestinoFisicoResponse> destinos) {
}
