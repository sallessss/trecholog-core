package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.dto.execution.ParadaExecucaoResponse;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.util.NavegacaoUtil;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ExecucaoMapper {

    private ExecucaoMapper() {
    }

    public static List<ParadaExecucaoResponse> paradas(List<DestinoFisico> destinos, Map<UUID, Long> quantidades) {
        return destinos.stream().map(destino -> new ParadaExecucaoResponse(destino.getId(),
                destino.getOrdemOtimizada(), destino.getOrdemOriginal(), destino.getEnderecoNormalizado(),
                destino.getLogradouro(), destino.getNumero(), destino.getComplemento(), destino.getLatitude(),
                destino.getLongitude(), destino.getStatus(), destino.getMotivoNaoRealizacao(),
                Math.toIntExact(quantidades.getOrDefault(destino.getId(), 0L)),
                NavegacaoUtil.link(destino.getLatitude(), destino.getLongitude()))).toList();
    }
}
