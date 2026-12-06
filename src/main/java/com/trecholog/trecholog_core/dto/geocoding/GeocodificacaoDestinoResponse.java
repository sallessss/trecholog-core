package com.trecholog.trecholog_core.dto.geocoding;

import com.trecholog.trecholog_core.enums.StatusGeocodificacao;

import java.time.Instant;
import java.util.UUID;

public record GeocodificacaoDestinoResponse(UUID destinoId, Double latitude, Double longitude,
                                           StatusGeocodificacao status, boolean necessitaCorrecao,
                                           String erro, Instant dataConsulta, String provedor, String atribuicao) {
}
