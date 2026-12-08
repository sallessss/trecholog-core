package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.route.PaginaRotasResponse;
import com.trecholog.trecholog_core.dto.route.RotaDetalheResponse;
import com.trecholog.trecholog_core.exception.AplicacaoException;
import com.trecholog.trecholog_core.mapper.RotaMapper;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.enums.StatusRota;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RotaService {

    private final RotaRepository rotaRepository;
    private final EncomendaRepository encomendaRepository;
    private final DestinoFisicoRepository destinoFisicoRepository;

    @Transactional
    public void excluir(UUID id, UUID usuarioId) {
        var rota = rotaRepository.buscarParaExclusao(id, usuarioId)
                .orElseThrow(() -> new AplicacaoException(HttpStatus.NOT_FOUND, "Rota não encontrada para o usuário autenticado."));

        if (rota.getStatus() == StatusRota.EM_ANDAMENTO) {
            throw new AplicacaoException(HttpStatus.CONFLICT, "Uma rota em andamento não pode ser excluída.");
        }
        encomendaRepository.excluirPorRotaId(id);
        destinoFisicoRepository.excluirPorRotaId(id);
        rotaRepository.delete(rota);
    }

    @Transactional(readOnly = true)
    public PaginaRotasResponse listar(UUID usuarioId, int pagina, int tamanho) {
        var resultado = rotaRepository.findAllByUsuarioId(usuarioId,
                PageRequest.of(pagina, tamanho, Sort.by(Sort.Order.desc("dataCriacao"), Sort.Order.desc("id"))));

        return new PaginaRotasResponse(resultado.getContent().stream().map(RotaMapper::resumo).toList(),
                pagina, tamanho, resultado.getTotalElements(), resultado.getTotalPages());
    }

    @Transactional(readOnly = true)
    public RotaDetalheResponse detalhar(UUID id, UUID usuarioId) {
        var rota = rotaRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new AplicacaoException(HttpStatus.NOT_FOUND, "Rota não encontrada para o usuário autenticado."));

        return RotaMapper.detalhe(rota, encomendaRepository.findAllByRotaId(id));
    }
}
