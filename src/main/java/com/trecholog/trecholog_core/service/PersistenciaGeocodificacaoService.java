package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.geocoding.DestinoGeocodificacaoSnapshot;
import com.trecholog.trecholog_core.dto.geocoding.GeocodificacaoDestinoResponse;
import com.trecholog.trecholog_core.dto.geocoding.ResultadoGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.exception.GeocodificacaoException;
import com.trecholog.trecholog_core.mapper.GeocodificacaoMapper;
import com.trecholog.trecholog_core.util.CoordenadasUtil;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PersistenciaGeocodificacaoService {

    private final RotaRepository rotaRepository;
    private final DestinoFisicoRepository destinoFisicoRepository;
    private final EncomendaRepository encomendaRepository;
    private final PersistenciaOtimizacaoService persistenciaOtimizacaoService;

    @Transactional(readOnly = true)
    public List<DestinoGeocodificacaoSnapshot> preparar(UUID rotaId, UUID usuarioId) {
        validarRota(rotaRepository.findByIdAndUsuarioId(rotaId, usuarioId).orElseThrow(this::rotaNaoEncontrada));
        var destinos = destinoFisicoRepository.findAllByRotaId(rotaId);
        var encomendas = encomendaRepository.findAllByRotaId(rotaId);
        var idsDestinos = destinos.stream().map(DestinoFisico::getId).collect(Collectors.toSet());
        var idsVinculados = encomendas.stream().map(Encomenda::getDestinoFisicoId).collect(Collectors.toSet());

        if (destinos.isEmpty() || idsVinculados.contains(null) || !idsDestinos.equals(idsVinculados)) {
            throw new GeocodificacaoException(HttpStatus.CONFLICT, "Conclua o agrupamento das encomendas antes de geocodificar.");
        }

        var porDestino = encomendas.stream().collect(Collectors.groupingBy(Encomenda::getDestinoFisicoId));

        return destinos.stream().sorted(Comparator.comparing(destino -> destino.getId().toString()))
                .map(destino -> new DestinoGeocodificacaoSnapshot(destino.getId(), rotaId, destino.getVersao(),
                        GeocodificacaoMapper.paraConsulta(destino), GeocodificacaoMapper.paraResultado(destino), porDestino.get(destino.getId()).stream()
                        .sorted(Comparator.comparing(Encomenda::getCodigoRastreamento))
                        .flatMap(encomenda -> CoordenadasUtil.interpretar(encomenda.getLatitudeOriginal(),
                                encomenda.getLongitudeOriginal()).stream()).distinct().toList())).toList();
    }

    @Transactional(readOnly = true)
    public Optional<ResultadoGeocodificacao> buscarCache(String chave) {
        return destinoFisicoRepository.findFirstByChaveGeocodificacaoAndStatusGeocodificacaoInOrderByDataGeocodificacaoDesc(
                chave, List.of(StatusGeocodificacao.GEOCODIFICADO, StatusGeocodificacao.NAO_ENCONTRADO,
                        StatusGeocodificacao.REVISAO_NECESSARIA, StatusGeocodificacao.FALHA)).map(GeocodificacaoMapper::paraResultado);
    }

    @Transactional
    public GeocodificacaoDestinoResponse persistir(UUID usuarioId, DestinoGeocodificacaoSnapshot snapshot, ResultadoGeocodificacao resultado) {
        Rota rota = rotaRepository.buscarParaGeocodificacao(snapshot.rotaId(), usuarioId).orElseThrow(this::rotaNaoEncontrada);
        validarRota(rota);
        DestinoFisico destino = destinoFisicoRepository.findById(snapshot.id()).orElseThrow(this::rotaNaoEncontrada);

        if (!destino.getRotaId().equals(snapshot.rotaId()) || destino.getVersao() != snapshot.versao()
                || !GeocodificacaoMapper.paraConsulta(destino).equals(snapshot.consulta())) {
            throw new GeocodificacaoException(HttpStatus.CONFLICT, "O destino foi alterado durante a consulta. Repita a operação; resultados anteriores já gravados foram preservados.");
        }

        ResultadoGeocodificacao atual = GeocodificacaoMapper.paraResultado(destino);

        if (Objects.equals(atual.coordenada(), resultado.coordenada()) && atual.status() == resultado.status()
                && Objects.equals(atual.erro(), resultado.erro()) && Objects.equals(atual.provedor(), resultado.provedor())
                && Objects.equals(atual.chave(), resultado.chave())
                && (resultado.chave() == null || Objects.equals(atual.dataConsulta(), resultado.dataConsulta()))) {
            return GeocodificacaoMapper.paraResponse(destino);
        }

        if (!Objects.equals(atual.coordenada(), resultado.coordenada())) {
            persistenciaOtimizacaoService.invalidar(rota);
            destino.setOrdemOtimizada(null);
            destino.setTempoEstimadoSegundos(null);
        }
        destino.setLatitude(resultado.coordenada() == null ? null : resultado.coordenada().latitude());
        destino.setLongitude(resultado.coordenada() == null ? null : resultado.coordenada().longitude());
        destino.setStatusGeocodificacao(resultado.status());
        destino.setErroGeocodificacao(resultado.erro());
        destino.setDataGeocodificacao(resultado.dataConsulta());
        destino.setProvedorGeocodificacao(resultado.provedor());
        destino.setChaveGeocodificacao(resultado.chave());

        destinoFisicoRepository.flush();
        return GeocodificacaoMapper.paraResponse(destino);
    }

    private void validarRota(Rota rota) {
        if (rota.getStatus() != StatusRota.PENDENTE) {
            throw new GeocodificacaoException(HttpStatus.CONFLICT, "A geocodificação só pode ser solicitada para rotas pendentes.");
        }
    }

    private GeocodificacaoException rotaNaoEncontrada() {
        return new GeocodificacaoException(HttpStatus.NOT_FOUND, "Rota ou destino não encontrado para o usuário informado.");
    }
}
