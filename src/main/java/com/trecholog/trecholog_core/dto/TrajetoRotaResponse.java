package com.trecholog.trecholog_core.dto;

import java.time.Instant;

public record TrajetoRotaResponse(double distanciaMetros, double duracaoSegundos,
                                  GeometriaTrajetoResponse geometria, Instant dataConsulta,
                                  String provedor, String perfil, String atribuicao) {
}
