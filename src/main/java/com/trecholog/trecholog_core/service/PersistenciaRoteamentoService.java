package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.routing.ConsultaRoteamento;
import com.trecholog.trecholog_core.dto.routing.PontoRoteamentoSnapshot;
import com.trecholog.trecholog_core.dto.routing.RotaOtimizadaResponse;
import com.trecholog.trecholog_core.dto.routing.RoteamentoSnapshot;
import com.trecholog.trecholog_core.dto.routing.TrajetoRotaResponse;
import com.trecholog.trecholog_core.exception.ExecucaoException;
import com.trecholog.trecholog_core.mapper.ExecucaoMapper;
import com.trecholog.trecholog_core.mapper.RoteamentoMapper;
import com.trecholog.trecholog_core.mapper.TrajetoMapper;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PersistenciaRoteamentoService {

    private static final Logger log = LoggerFactory.getLogger(PersistenciaRoteamentoService.class);
    private final RotaRepository rotaRepository;
    private final DestinoFisicoRepository destinoFisicoRepository;
    private final EncomendaRepository encomendaRepository;
    private final ValidacaoExecucaoService validacaoExecucaoService;
    private final TrajetoMapper trajetoMapper;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ConsultaRoteamento consultar(UUID rotaId, UUID usuarioId, String erro) {
        Rota rota = rotaRepository.findByIdAndUsuarioId(rotaId, usuarioId).orElseThrow(this::naoEncontrada);
        var destinos = destinosOrdenados(rotaId);
        var encomendas = encomendaRepository.findAllByRotaId(rotaId);
        validacaoExecucaoService.validarOtimizacao(rota, destinos, encomendas);
        var trajeto = cache(rota);

        return new ConsultaRoteamento(snapshot(rota, destinos), resposta(rota, destinos, encomendas, trajeto, trajeto == null ? erro : null));
    }

    @Transactional
    public RotaOtimizadaResponse persistir(UUID usuarioId, RoteamentoSnapshot esperado, TrajetoRotaResponse trajeto) {
        Rota rota = rotaRepository.buscarParaExecucao(esperado.rotaId(), usuarioId).orElseThrow(this::naoEncontrada);
        var destinos = destinosOrdenados(rota.getId());
        var encomendas = encomendaRepository.findAllByRotaId(rota.getId());
        validacaoExecucaoService.validarOtimizacao(rota, destinos, encomendas);

        if (!snapshot(rota, destinos).equals(esperado)) {
            throw new ExecucaoException(HttpStatus.CONFLICT, "A sequência ou as coordenadas mudaram durante o roteamento. Consulte novamente.");
        }

        rota.setTrajetoRoteado(trajetoMapper.serializar(trajeto));
        rotaRepository.flush();

        return resposta(rota, destinos, encomendas, trajeto, null);
    }

    private List<DestinoFisico> destinosOrdenados(UUID rotaId) {
        return destinoFisicoRepository.findAllByRotaId(rotaId).stream()
                .sorted(Comparator.comparing(DestinoFisico::getOrdemOtimizada, Comparator.nullsLast(Integer::compareTo))).toList();
    }

    private RoteamentoSnapshot snapshot(Rota rota, List<DestinoFisico> destinos) {
        return new RoteamentoSnapshot(rota.getId(), rota.getDataOtimizacao(), rota.getPerfilOtimizacao(),
                CoordenadaGeografica.de(rota.getLatitudeOrigem(), rota.getLongitudeOrigem()).orElseThrow(),
                destinos.stream().map(destino -> new PontoRoteamentoSnapshot(destino.getId(), destino.getOrdemOtimizada(),
                        CoordenadaGeografica.de(destino.getLatitude(), destino.getLongitude()).orElseThrow())).toList());
    }

    private RotaOtimizadaResponse resposta(Rota rota, List<DestinoFisico> destinos, List<Encomenda> encomendas, TrajetoRotaResponse trajeto, String erro) {
        var quantidades = encomendas.stream().collect(Collectors.groupingBy(Encomenda::getDestinoFisicoId, Collectors.counting()));
        return RoteamentoMapper.paraResponse(rota, ExecucaoMapper.paradas(destinos, quantidades), trajeto, erro);
    }

    private TrajetoRotaResponse cache(Rota rota) {
        if (rota.getTrajetoRoteado() == null) {
            return null;
        }

        try {
            return trajetoMapper.desserializar(rota.getTrajetoRoteado());
        } catch (JacksonException exception) {
            log.warn("Trajeto persistido inválido para a rota {}. Será consultado novamente.", rota.getId());
            return null;
        }
    }

    private ExecucaoException naoEncontrada() {
        return new ExecucaoException(HttpStatus.NOT_FOUND, "Rota não encontrada para o usuário informado.");
    }
}
