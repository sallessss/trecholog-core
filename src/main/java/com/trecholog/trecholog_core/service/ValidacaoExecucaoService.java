package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.exception.ExecucaoException;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class ValidacaoExecucaoService {

    public void validarOtimizacao(Rota rota, List<DestinoFisico> destinos, List<Encomenda> encomendas) {
        if (rota.getDataOtimizacao() == null || destinos.isEmpty()
                || rota.getPerfilOtimizacao() == null || rota.getPerfilOtimizacao().isBlank()) {
            throw new ExecucaoException(HttpStatus.CONFLICT, "Otimize a rota antes de consultar o trajeto ou iniciar a execução.");
        }

        var ordens = destinos.stream().map(DestinoFisico::getOrdemOtimizada).filter(java.util.Objects::nonNull).sorted().toList();
        var ids = destinos.stream().map(DestinoFisico::getId).collect(Collectors.toSet());
        var vinculados = encomendas.stream().map(Encomenda::getDestinoFisicoId).collect(Collectors.toSet());

        if (!ordens.equals(IntStream.rangeClosed(1, destinos.size()).boxed().toList())
                || vinculados.contains(null) || !ids.equals(vinculados)) {
            throw new ExecucaoException(HttpStatus.CONFLICT, "A sequência otimizada ou os vínculos estão inconsistentes. Revise a rota.");
        }

        if (CoordenadaGeografica.de(rota.getLatitudeOrigem(), rota.getLongitudeOrigem()).isEmpty()
                || destinos.stream().anyMatch(destino -> CoordenadaGeografica.de(destino.getLatitude(), destino.getLongitude()).isEmpty())) {
            throw new ExecucaoException(HttpStatus.UNPROCESSABLE_CONTENT, "Há coordenadas inválidas. Corrija e otimize a rota novamente.");
        }
    }
}
