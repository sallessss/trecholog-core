package com.trecholog.trecholog_core.dto.geocoding;

import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;

import java.time.Instant;

public record ResultadoGeocodificacao(StatusGeocodificacao status, CoordenadaGeografica coordenada,
                                      String erro, Instant dataConsulta, String provedor, String chave) {
}
