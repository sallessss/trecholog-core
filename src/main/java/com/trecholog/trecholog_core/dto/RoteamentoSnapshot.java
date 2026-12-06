package com.trecholog.trecholog_core.dto;

import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoteamentoSnapshot(UUID rotaId, Instant dataOtimizacao, String perfil,
                                 CoordenadaGeografica origem, List<PontoRoteamentoSnapshot> pontos) {
}
