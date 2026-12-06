package com.trecholog.trecholog_core.dto.geocoding;

import com.trecholog.trecholog_core.model.CoordenadaGeografica;

import java.util.List;
import java.util.UUID;

public record DestinoGeocodificacaoSnapshot(UUID id, UUID rotaId, long versao,
                                           ConsultaGeocodificacao consulta, ResultadoGeocodificacao resultadoAtual,
                                           List<CoordenadaGeografica> coordenadasOriginais) {
}
