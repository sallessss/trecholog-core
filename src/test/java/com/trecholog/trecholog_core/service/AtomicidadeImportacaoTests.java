package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.model.Usuario;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import com.trecholog.trecholog_core.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.UUID;

import static com.trecholog.trecholog_core.support.ArquivoRotaFixture.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
class AtomicidadeImportacaoTests {

    @Autowired
    private ImportacaoRotaService importacaoRotaService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RotaRepository rotaRepository;

    @MockitoSpyBean
    private EncomendaRepository encomendaRepository;

    @Test
    void deveDesfazerCriacaoDaRotaSePersistenciaDeEncomendasFalhar() {
        Usuario usuario = new Usuario();
        usuario.setNome("Entregador de teste");
        usuario.setEmail(UUID.randomUUID() + "@example.com");
        usuario.setSenha("hash-apenas-para-teste-de-importacao");
        usuarioRepository.saveAndFlush(usuario);
        try {
            doThrow(new DataIntegrityViolationException("Falha de persistência simulada"))
                    .when(encomendaRepository).saveAllAndFlush(anyList());

            assertThatThrownBy(() -> importacaoRotaService.importar(csv(LINHA_VALIDA), usuario.getId(), "Rota teste"))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThat(rotaRepository.findAllByUsuarioId(usuario.getId())).isEmpty();
        } finally {
            usuarioRepository.deleteById(usuario.getId());
        }
    }
}
