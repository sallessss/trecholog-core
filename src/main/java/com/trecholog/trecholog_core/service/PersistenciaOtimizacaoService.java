package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.optimization.DestinoOtimizacaoSnapshot;
import com.trecholog.trecholog_core.dto.optimization.OtimizacaoRotaResponse;
import com.trecholog.trecholog_core.dto.optimization.OtimizacaoSnapshot;
import com.trecholog.trecholog_core.dto.optimization.ResultadoOtimizacao;
import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.exception.OtimizacaoException;
import com.trecholog.trecholog_core.mapper.OtimizacaoMapper;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.MatrizDeslocamento;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PersistenciaOtimizacaoService {

    private final RotaRepository rotaRepository;
    private final DestinoFisicoRepository destinoFisicoRepository;
    private final EncomendaRepository encomendaRepository;

    @Transactional(readOnly = true)
    public OtimizacaoSnapshot preparar(UUID rotaId, UUID usuarioId) {
        Rota rota = rotaRepository.findByIdAndUsuarioId(rotaId, usuarioId).orElseThrow(this::naoEncontrada);
        validarRota(rota);
        return snapshot(rota, carregarDestinos(rotaId));
    }

    @Transactional
    public OtimizacaoRotaResponse persistir(UUID usuarioId, OtimizacaoSnapshot anterior, CoordenadaGeografica origem, ResultadoOtimizacao resultado, MatrizDeslocamento matriz, String provedor, String perfil) {
        Rota rota = rotaRepository.buscarParaOtimizacao(anterior.rotaId(), usuarioId).orElseThrow(this::naoEncontrada);
        validarRota(rota);
        List<DestinoFisico> destinos = carregarDestinos(rota.getId());
        
        if (!snapshot(rota, destinos).equals(anterior)) {
            throw new OtimizacaoException(HttpStatus.CONFLICT, "A rota ou seus destinos foram alterados durante o cálculo. Repita a otimização.");
        }
        
        rota.setLatitudeOrigem(origem.latitude());
        rota.setLongitudeOrigem(origem.longitude());
        rota.setDuracaoEstimada(resultado.duracaoSegundos());
        rota.setDistanciaEstimada(resultado.distanciaMetros());
        rota.setDuracaoOriginalEstimada(resultado.duracaoOriginalSegundos());
        rota.setDistanciaOriginalEstimada(resultado.distanciaOriginalMetros());
        rota.setDataOtimizacao(Instant.now());
        rota.setTrajetoRoteado(null);
        rota.setProvedorOtimizacao(provedor);
        rota.setPerfilOtimizacao(perfil);
        rota.setLimiteIteracoesAtingido(resultado.limiteIteracoesAtingido());
        
        int anteriorIndice = 0;
        for (int ordem = 0; ordem < resultado.sequencia().size(); ordem++) {
            int indice = resultado.sequencia().get(ordem);
            DestinoFisico destino = destinos.get(indice - 1);
            destino.setOrdemOtimizada(ordem + 1);
            destino.setTempoEstimadoSegundos(matriz.tempo(anteriorIndice, indice));
            anteriorIndice = indice;
        }
        
        destinoFisicoRepository.flush();
        rotaRepository.flush();
        return OtimizacaoMapper.paraResponse(rota, destinos);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void invalidar(Rota rota) {
        if (rota.getDataOtimizacao() == null) {
            return;
        }
        
        rota.setLatitudeOrigem(null);
        rota.setLongitudeOrigem(null);
        rota.setDistanciaEstimada(null);
        rota.setDuracaoEstimada(null);
        rota.setDistanciaOriginalEstimada(null);
        rota.setDuracaoOriginalEstimada(null);
        rota.setDataOtimizacao(null);
        rota.setTrajetoRoteado(null);
        rota.setProvedorOtimizacao(null);
        rota.setPerfilOtimizacao(null);
        rota.setLimiteIteracoesAtingido(false);
        
        // A versão da rota protege o resultado derivado; as versões dos endereços continuam válidas para a geocodificação em lote.
        destinoFisicoRepository.limparOtimizacao(rota.getId());
    }

    private List<DestinoFisico> carregarDestinos(UUID rotaId) {
        var destinos = destinoFisicoRepository.findAllByRotaId(rotaId).stream()
                .sorted(Comparator.comparing(DestinoFisico::getId)).toList();
        var idsDestinos = destinos.stream().map(DestinoFisico::getId).collect(Collectors.toSet());
        var idsVinculados = encomendaRepository.findAllByRotaId(rotaId).stream()
                .map(Encomenda::getDestinoFisicoId).collect(Collectors.toSet());
        
        if (destinos.isEmpty() || idsVinculados.contains(null) || !idsDestinos.equals(idsVinculados)) {
            throw new OtimizacaoException(HttpStatus.CONFLICT, "Conclua o agrupamento de todas as encomendas antes de otimizar.");
        }
        
        return destinos;
    }

    private OtimizacaoSnapshot snapshot(Rota rota, List<DestinoFisico> destinos) {
        var pontos = destinos.stream().map(destino -> new DestinoOtimizacaoSnapshot(destino.getId(), destino.getVersao(),
                destino.getLogradouro(), destino.getNumero(), destino.getOrdemOriginal(),
                CoordenadaGeografica.de(destino.getLatitude(), destino.getLongitude()).orElseThrow(() ->
                        new OtimizacaoException(HttpStatus.UNPROCESSABLE_CONTENT, "O destino " + destino.getId() + " está sem coordenadas válidas. Conclua a geocodificação ou correção.")),
                destino.getBairro(), destino.getCidade(), destino.getEstado())).toList();
        return new OtimizacaoSnapshot(rota.getId(), rota.getVersao(), pontos);
    }

    private void validarRota(Rota rota) {
        if (rota.getStatus() != StatusRota.PENDENTE) {
            throw new OtimizacaoException(HttpStatus.CONFLICT, "A otimização só pode ser realizada para rotas pendentes.");
        }
    }

    private OtimizacaoException naoEncontrada() {
        return new OtimizacaoException(HttpStatus.NOT_FOUND, "Rota não encontrada para o usuário informado.");
    }
}
