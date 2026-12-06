package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.dto.ParadaExecucaoResponse;
import com.trecholog.trecholog_core.dto.RotaOtimizadaResponse;
import com.trecholog.trecholog_core.dto.TrajetoRotaResponse;
import com.trecholog.trecholog_core.model.Rota;
import java.util.List;

public final class RoteamentoMapper {

    private RoteamentoMapper() {
    }

    public static RotaOtimizadaResponse paraResponse(Rota rota, List<ParadaExecucaoResponse> paradas, TrajetoRotaResponse trajeto, String erro) {
        return new RotaOtimizadaResponse(rota.getId(), rota.getStatus(), rota.getLatitudeOrigem(),
                rota.getLongitudeOrigem(), rota.getDistanciaEstimada(), rota.getDuracaoEstimada(),
                rota.getDistanciaOriginalEstimada(), rota.getDuracaoOriginalEstimada(),
                rota.getDataOtimizacao(), paradas, trajeto, erro);
    }
}
