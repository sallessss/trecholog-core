package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.dto.optimization.OtimizacaoRotaResponse;
import com.trecholog.trecholog_core.dto.optimization.ParadaOtimizadaResponse;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Rota;

import java.util.Comparator;
import java.util.List;

public final class OtimizacaoMapper {

    private OtimizacaoMapper() {
    }

    public static OtimizacaoRotaResponse paraResponse(Rota rota, List<DestinoFisico> destinos) {
        var paradas = destinos.stream().sorted(Comparator.comparing(DestinoFisico::getOrdemOtimizada))
                .map(destino -> new ParadaOtimizadaResponse(destino.getId(), destino.getOrdemOtimizada(),
                        destino.getOrdemOriginal(), destino.getLogradouro(), destino.getNumero(), destino.getLatitude(),
                        destino.getLongitude(), destino.getTempoEstimadoSegundos())).toList();

        boolean comparacao = rota.getDuracaoOriginalEstimada() != null;

        return new OtimizacaoRotaResponse(rota.getId(), rota.getLatitudeOrigem(), rota.getLongitudeOrigem(),
                rota.getDistanciaEstimada(), rota.getDuracaoEstimada(), comparacao,
                rota.getDistanciaOriginalEstimada(), rota.getDuracaoOriginalEstimada(),
                comparacao ? Math.max(0, rota.getDuracaoOriginalEstimada() - rota.getDuracaoEstimada()) : null,
                rota.getDataOtimizacao(), rota.getProvedorOtimizacao(), rota.getPerfilOtimizacao(),
                rota.isLimiteIteracoesAtingido(), "OSRM / © OpenStreetMap contributors (ODbL)", paradas);
    }
}
