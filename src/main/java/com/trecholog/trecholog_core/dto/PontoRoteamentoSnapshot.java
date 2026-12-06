package com.trecholog.trecholog_core.dto;

import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import java.util.UUID;

public record PontoRoteamentoSnapshot(UUID destinoId, int ordem, CoordenadaGeografica coordenada) {
}
