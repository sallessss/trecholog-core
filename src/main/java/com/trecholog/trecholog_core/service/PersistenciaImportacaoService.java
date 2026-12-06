package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.importing.DadosImportacao;
import com.trecholog.trecholog_core.dto.importing.ImportacaoRotaResponse;
import com.trecholog.trecholog_core.dto.importing.LinhaImportacao;
import com.trecholog.trecholog_core.exception.ImportacaoException;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import com.trecholog.trecholog_core.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PersistenciaImportacaoService {

    private final UsuarioRepository usuarioRepository;
    private final RotaRepository rotaRepository;
    private final EncomendaRepository encomendaRepository;

    @Transactional
    public ImportacaoRotaResponse persistir(UUID usuarioId, String nome, DadosImportacao dados) {
        usuarioRepository.buscarParaImportacao(usuarioId).orElseThrow(() ->
                new ImportacaoException(HttpStatus.NOT_FOUND, "Usuário não encontrado.", List.of()));

        if (rotaRepository.existeImportacao(usuarioId, dados.identificadorOriginal().strip())) {
            throw new ImportacaoException(HttpStatus.CONFLICT, "Esta rota já foi importada para o usuário informado. Nenhuma encomenda foi duplicada.", List.of());
        }

        Rota rota = new Rota();
        rota.setUsuarioId(usuarioId);
        rota.setNome(nome);
        rota.setIdentificadorOriginal(dados.identificadorOriginal());

        rotaRepository.saveAndFlush(rota);

        List<Encomenda> encomendas = dados.linhas().stream()
                .map(linha -> criarEncomenda(rota.getId(), linha)).toList();

        encomendaRepository.saveAllAndFlush(encomendas);

        return new ImportacaoRotaResponse(rota.getId(), rota.getNome(), rota.getIdentificadorOriginal(),
                encomendas.size(), dados.avisos());
    }

    private Encomenda criarEncomenda(UUID rotaId, LinhaImportacao linha) {
        var campos = linha.valores();

        Encomenda encomenda = new Encomenda();
        encomenda.setRotaId(rotaId);
        encomenda.setIdentificadorOriginal(campos.get("AT ID"));
        encomenda.setSequenceOriginal(campos.get("Sequence"));
        encomenda.setStopOriginal(campos.get("Stop"));
        encomenda.setCodigoRastreamento(campos.get("SPX TN"));
        encomenda.setEnderecoOriginal(campos.get("Destination Address"));
        encomenda.setBairroOriginal(campos.get("Bairro"));
        encomenda.setCidadeOriginal(campos.get("City"));
        encomenda.setCepOriginal(campos.get("Zipcode/Postal code"));
        encomenda.setLatitudeOriginal(campos.get("Latitude"));
        encomenda.setLongitudeOriginal(campos.get("Longitude"));

        return encomenda;
    }
}
