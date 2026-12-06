package com.trecholog.trecholog_core.dto.optimization;

import java.util.List;
import java.util.UUID;

public record OtimizacaoSnapshot(UUID rotaId, long versaoRota, List<DestinoOtimizacaoSnapshot> destinos) {
}
