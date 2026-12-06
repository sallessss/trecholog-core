package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.AgrupamentoDestinoResponse;
import com.trecholog.trecholog_core.dto.DestinoFisicoResponse;
import com.trecholog.trecholog_core.dto.EncomendaDestinoResponse;
import com.trecholog.trecholog_core.dto.GrupoDestino;
import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.exception.AgrupamentoException;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AgrupamentoDestinoService {

    private final RotaRepository rotaRepository;
    private final EncomendaRepository encomendaRepository;
    private final DestinoFisicoRepository destinoFisicoRepository;
    private final IdentificacaoDestinoService identificacaoDestinoService;

    @Transactional
    public AgrupamentoDestinoResponse agrupar(UUID rotaId, UUID usuarioId) {
        var rota = rotaRepository.buscarParaAgrupamento(rotaId, usuarioId).orElseThrow(this::rotaNaoEncontrada);

        if (rota.getStatus() != StatusRota.PENDENTE) {
            throw new AgrupamentoException(HttpStatus.CONFLICT, "O agrupamento só pode ser solicitado para rotas pendentes.");
        }

        List<Encomenda> encomendas = encomendaRepository.findAllByRotaId(rotaId);

        if (encomendas.isEmpty()) {
            throw new AgrupamentoException(HttpStatus.UNPROCESSABLE_CONTENT, "A rota não possui encomendas para agrupar.");
        }

        List<DestinoFisico> destinos = destinoFisicoRepository.findAllByRotaId(rotaId);

        if (!destinos.isEmpty()) {
            validarAgrupamentoExistente(destinos, encomendas);
            return resposta(rotaId, destinos, encomendas);
        }

        List<GrupoDestino> grupos = identificacaoDestinoService.identificar(encomendas);

        destinos = grupos.stream().map(grupo -> criarDestino(rotaId, grupo)).toList();

        destinoFisicoRepository.saveAllAndFlush(destinos);

        for (int indice = 0; indice < grupos.size(); indice++) {
            UUID destinoId = destinos.get(indice).getId();
            grupos.get(indice).encomendas().forEach(encomenda -> encomenda.setDestinoFisicoId(destinoId));
        }

        encomendaRepository.flush();
        return resposta(rotaId, destinos, encomendas);
    }

    @Transactional(readOnly = true)
    public AgrupamentoDestinoResponse consultar(UUID rotaId, UUID usuarioId) {
        rotaRepository.findByIdAndUsuarioId(rotaId, usuarioId).orElseThrow(this::rotaNaoEncontrada);

        return resposta(rotaId, destinoFisicoRepository.findAllByRotaId(rotaId),
                encomendaRepository.findAllByRotaId(rotaId));
    }

    private void validarAgrupamentoExistente(List<DestinoFisico> destinos, List<Encomenda> encomendas) {
        Set<UUID> idsDestinos = destinos.stream().map(DestinoFisico::getId).collect(Collectors.toSet());
        Set<UUID> idsVinculados = encomendas.stream().map(Encomenda::getDestinoFisicoId).collect(Collectors.toSet());

        if (idsVinculados.contains(null) || !idsDestinos.equals(idsVinculados)) {
            throw new AgrupamentoException(HttpStatus.CONFLICT, "A rota possui um agrupamento parcial ou inconsistente. Revise os vínculos antes de agrupar novamente.");
        }
    }

    private DestinoFisico criarDestino(UUID rotaId, GrupoDestino grupo) {
        var endereco = grupo.endereco();
        DestinoFisico destino = new DestinoFisico();
        destino.setRotaId(rotaId);
        destino.setEnderecoNormalizado(vazioParaNulo(endereco.endereco()));
        destino.setLogradouro(vazioParaNulo(endereco.logradouro()));
        destino.setNumero(vazioParaNulo(endereco.numero()));
        destino.setComplemento(vazioParaNulo(endereco.complemento()));
        destino.setBairro(vazioParaNulo(endereco.bairro()));
        destino.setCidade(vazioParaNulo(endereco.cidade()));
        destino.setEstado(vazioParaNulo(endereco.estado()));
        destino.setCep(vazioParaNulo(endereco.cep()));
        destino.setLatitude(grupo.latitude());
        destino.setLongitude(grupo.longitude());
        destino.setOrdemOriginal(grupo.encomendas().stream().map(Encomenda::getSequenceOriginal)
                .map(this::sequenciaOriginal).filter(Objects::nonNull).min(Integer::compareTo).orElse(null));
        destino.setNecessitaRevisao(grupo.necessitaRevisao());
        destino.setMotivoRevisao(grupo.motivoRevisao());

        return destino;
    }

    private Integer sequenciaOriginal(String valor) {
        if (valor == null) {
            return null;
        }

        try {
            BigDecimal numero = new BigDecimal(valor.strip().replace(',', '.'));
            if (numero.signum() <= 0 || numero.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
                return null;
            }
            return numero.intValueExact();
        } catch (NumberFormatException | ArithmeticException exception) {
            return null;
        }
    }

    private String vazioParaNulo(String valor) {
        return valor.isEmpty() ? null : valor;
    }

    private AgrupamentoDestinoResponse resposta(UUID rotaId, List<DestinoFisico> destinos, List<Encomenda> encomendas) {
        Map<UUID, List<Encomenda>> porDestino = encomendas.stream()
                .filter(encomenda -> encomenda.getDestinoFisicoId() != null)
                .collect(Collectors.groupingBy(Encomenda::getDestinoFisicoId));
        List<DestinoFisicoResponse> respostas = destinos.stream()
                .sorted(Comparator.comparing(DestinoFisico::getOrdemOriginal, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(destino -> destino.getId().toString()))
                .map(destino -> respostaDestino(destino, porDestino.getOrDefault(destino.getId(), List.of()))).toList();
        int semDestino = (int) encomendas.stream().filter(encomenda -> encomenda.getDestinoFisicoId() == null).count();

        return new AgrupamentoDestinoResponse(rotaId, encomendas.size(), respostas.size(), semDestino,
                respostas.stream().filter(DestinoFisicoResponse::necessitaRevisao).count(), respostas);
    }

    private DestinoFisicoResponse respostaDestino(DestinoFisico destino, List<Encomenda> encomendas) {
        List<EncomendaDestinoResponse> originais = encomendas.stream()
                .sorted(Comparator.comparing(Encomenda::getCodigoRastreamento))
                .map(encomenda -> new EncomendaDestinoResponse(encomenda.getId(), encomenda.getCodigoRastreamento(),
                        encomenda.getSequenceOriginal(), encomenda.getStopOriginal(), encomenda.getEnderecoOriginal(),
                        encomenda.getBairroOriginal(), encomenda.getCidadeOriginal(), encomenda.getEstadoOriginal(),
                        encomenda.getCepOriginal(), encomenda.getLatitudeOriginal(), encomenda.getLongitudeOriginal())).toList();

        return new DestinoFisicoResponse(destino.getId(), destino.getEnderecoNormalizado(), destino.getLogradouro(),
                destino.getNumero(), destino.getComplemento(), destino.getBairro(), destino.getCidade(), destino.getEstado(),
                destino.getCep(), destino.getLatitude(), destino.getLongitude(), destino.getOrdemOriginal(),
                destino.getStatus(), destino.isNecessitaRevisao(), destino.getMotivoRevisao(), originais.size(), originais);
    }

    private AgrupamentoException rotaNaoEncontrada() {
        return new AgrupamentoException(HttpStatus.NOT_FOUND, "Rota não encontrada para o usuário informado.");
    }
}
