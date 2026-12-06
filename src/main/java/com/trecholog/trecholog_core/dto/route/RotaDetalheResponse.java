package com.trecholog.trecholog_core.dto.route;

import java.util.List;

public record RotaDetalheResponse(RotaResumoResponse rota, Double latitudeOrigem, Double longitudeOrigem,
                                  Double distanciaEstimadaMetros, Double duracaoEstimadaSegundos,
                                  List<EncomendaResponse> encomendas) {
}
