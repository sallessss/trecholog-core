package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.execution.ProgressoRotaResponse;
import com.trecholog.trecholog_core.enums.StatusDestinoFisico;
import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.exception.ExecucaoException;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExecucaoRotaService {

    private final RotaRepository rotaRepository;
    private final DestinoFisicoRepository destinoFisicoRepository;
    private final EncomendaRepository encomendaRepository;
    private final ValidacaoExecucaoService validacaoExecucaoService;

    @Transactional
    public ProgressoRotaResponse iniciar(UUID rotaId, UUID usuarioId) {
        Rota rota = rotaRepository.buscarParaExecucao(rotaId, usuarioId).orElseThrow(this::naoEncontrada);
        var destinos = destinoFisicoRepository.findAllByRotaId(rotaId);
        var encomendas = encomendaRepository.findAllByRotaId(rotaId);

        if (rota.getStatus() == StatusRota.CONCLUIDA) {
            throw new ExecucaoException(HttpStatus.CONFLICT, "A rota já foi concluída.");
        }

        if (rota.getStatus() == StatusRota.PENDENTE) {
            validacaoExecucaoService.validarOtimizacao(rota, destinos, encomendas);
            if (destinos.stream().anyMatch(destino -> destino.getStatus() != StatusDestinoFisico.PENDENTE)) {
                throw new ExecucaoException(HttpStatus.CONFLICT, "A rota possui paradas resolvidas antes do início. Revise os dados.");
            }
            rota.setStatus(StatusRota.EM_ANDAMENTO);
            rota.setDataInicio(Instant.now());
        }
        return progresso(rota, destinos, encomendas);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProgressoRotaResponse consultarProgresso(UUID rotaId, UUID usuarioId) {
        Rota rota = rotaRepository.findByIdAndUsuarioId(rotaId, usuarioId).orElseThrow(this::naoEncontrada);
        return progresso(rota, destinoFisicoRepository.findAllByRotaId(rotaId), encomendaRepository.findAllByRotaId(rotaId));
    }

    @Transactional
    public ProgressoRotaResponse concluir(UUID paradaId, UUID usuarioId) {
        return resolver(paradaId, usuarioId, StatusDestinoFisico.CONCLUIDA, null);
    }

    @Transactional
    public ProgressoRotaResponse naoRealizar(UUID paradaId, UUID usuarioId, String motivo) {
        if (motivo == null || motivo.isBlank() || motivo.length() > 1000) {
            throw new ExecucaoException(HttpStatus.BAD_REQUEST, "Informe um motivo de não realização com até 1000 caracteres.");
        }
        return resolver(paradaId, usuarioId, StatusDestinoFisico.NAO_REALIZADA, motivo.strip());
    }

    private ProgressoRotaResponse resolver(UUID paradaId, UUID usuarioId, StatusDestinoFisico status, String motivo) {
        UUID rotaId = destinoFisicoRepository.buscarRotaId(paradaId).orElseThrow(this::naoEncontrada);
        Rota rota = rotaRepository.buscarParaExecucao(rotaId, usuarioId).orElseThrow(this::naoEncontrada);
        DestinoFisico parada = destinoFisicoRepository.findById(paradaId).orElseThrow(this::naoEncontrada);

        if (parada.getStatus() == status && java.util.Objects.equals(parada.getMotivoNaoRealizacao(), motivo)) {
            return progresso(rota, destinoFisicoRepository.findAllByRotaId(rotaId), encomendaRepository.findAllByRotaId(rotaId));
        }

        if (rota.getStatus() != StatusRota.EM_ANDAMENTO || parada.getStatus() != StatusDestinoFisico.PENDENTE) {
            throw new ExecucaoException(HttpStatus.CONFLICT, "Inicie a rota e resolva apenas paradas pendentes. Paradas já resolvidas não podem ser alteradas.");
        }

        parada.setStatus(status);
        parada.setMotivoNaoRealizacao(motivo);

        var destinos = destinoFisicoRepository.findAllByRotaId(rotaId);
        if (destinos.stream().noneMatch(destino -> destino.getStatus() == StatusDestinoFisico.PENDENTE)) {
            rota.setStatus(StatusRota.CONCLUIDA);
            rota.setDataConclusao(Instant.now());
        }

        destinoFisicoRepository.flush();
        rotaRepository.flush();
        return progresso(rota, destinos, encomendaRepository.findAllByRotaId(rotaId));
    }

    private ProgressoRotaResponse progresso(Rota rota, List<DestinoFisico> destinos, List<Encomenda> encomendas) {
        long concluidas = destinos.stream().filter(destino -> destino.getStatus() == StatusDestinoFisico.CONCLUIDA).count();
        long naoRealizadas = destinos.stream().filter(destino -> destino.getStatus() == StatusDestinoFisico.NAO_REALIZADA).count();
        Map<UUID, StatusDestinoFisico> statusPorDestino = destinos.stream().collect(Collectors.toMap(DestinoFisico::getId, DestinoFisico::getStatus));
        long encomendasConcluidas = encomendas.stream().filter(encomenda -> statusPorDestino.get(encomenda.getDestinoFisicoId()) == StatusDestinoFisico.CONCLUIDA).count();
        long encomendasNaoRealizadas = encomendas.stream().filter(encomenda -> statusPorDestino.get(encomenda.getDestinoFisicoId()) == StatusDestinoFisico.NAO_REALIZADA).count();
        UUID proxima = destinos.stream().filter(destino -> destino.getStatus() == StatusDestinoFisico.PENDENTE && destino.getOrdemOtimizada() != null)
                .min(Comparator.comparing(DestinoFisico::getOrdemOtimizada)).map(DestinoFisico::getId).orElse(null);
        return new ProgressoRotaResponse(rota.getId(), rota.getStatus(), destinos.size(), destinos.size() - concluidas - naoRealizadas,
                concluidas, naoRealizadas, destinos.isEmpty() ? 0 : 100.0 * (concluidas + naoRealizadas) / destinos.size(),
                encomendas.size(), encomendas.size() - encomendasConcluidas - encomendasNaoRealizadas, encomendasConcluidas,
                encomendasNaoRealizadas, proxima, rota.getDataInicio(), rota.getDataConclusao());
    }

    private ExecucaoException naoEncontrada() {
        return new ExecucaoException(HttpStatus.NOT_FOUND, "Rota ou parada não encontrada para o usuário informado.");
    }
}
