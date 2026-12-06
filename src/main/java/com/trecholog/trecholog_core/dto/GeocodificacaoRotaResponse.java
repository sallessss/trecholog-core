package com.trecholog.trecholog_core.dto;

import java.util.List;
import java.util.UUID;

public record GeocodificacaoRotaResponse(UUID rotaId, int quantidadeDestinos, long destinosComCoordenadas,
                                        long destinosSemCoordenadas, List<GeocodificacaoDestinoResponse> destinos) {
}
