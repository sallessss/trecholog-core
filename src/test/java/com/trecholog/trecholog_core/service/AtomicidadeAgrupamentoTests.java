package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.model.Usuario;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.trecholog.trecholog_core.support.EncomendaFixture.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
class AtomicidadeAgrupamentoTests {

    @Autowired
    private AgrupamentoDestinoService service;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RotaRepository rotaRepository;
    @Autowired
    private DestinoFisicoRepository destinoFisicoRepository;
    @MockitoSpyBean
    private EncomendaRepository encomendaRepository;

    @Test
    void deveDesfazerDestinosEVinculosSePersistenciaFalhar() {
        Cenario cenario = criarCenario();
        try {
            doThrow(new DataIntegrityViolationException("Falha simulada ao gravar vínculos"))
                    .when(encomendaRepository).flush();
            assertThatThrownBy(() -> service.agrupar(cenario.rotaId(), cenario.usuarioId()))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThat(destinoFisicoRepository.findAllByRotaId(cenario.rotaId())).isEmpty();
            assertThat(encomendaRepository.findById(cenario.encomendaId()).orElseThrow().getDestinoFisicoId()).isNull();
        } finally {
            limpar(cenario);
        }
    }

    @Test
    void deveSerializarAgrupamentosSimultaneosSemDuplicarDestinos() throws Exception {
        Cenario cenario = criarCenario();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var inicio = new CountDownLatch(1);
            var primeira = executor.submit(() -> {
                inicio.await();
                return service.agrupar(cenario.rotaId(), cenario.usuarioId());
            });
            var segunda = executor.submit(() -> {
                inicio.await();
                return service.agrupar(cenario.rotaId(), cenario.usuarioId());
            });
            inicio.countDown();
            assertThat(primeira.get(20, TimeUnit.SECONDS)).isEqualTo(segunda.get(20, TimeUnit.SECONDS));
            assertThat(destinoFisicoRepository.findAllByRotaId(cenario.rotaId())).hasSize(1);
            assertThat(encomendaRepository.findAllByRotaId(cenario.rotaId())).hasSize(1);
        } finally {
            limpar(cenario);
        }
    }

    private Cenario criarCenario() {
        Usuario usuario = new Usuario();
        usuario.setNome("Entregador de teste");
        usuario.setEmail(UUID.randomUUID() + "@example.com");
        usuario.setSenha("hash-apenas-para-teste");
        usuarioRepository.saveAndFlush(usuario);
        Rota rota = new Rota();
        rota.setUsuarioId(usuario.getId());
        rota.setNome("Rota de teste");
        rotaRepository.saveAndFlush(rota);
        var encomenda = nova("BR001", "Rua X, 120");
        encomenda.setRotaId(rota.getId());
        encomendaRepository.saveAndFlush(encomenda);
        return new Cenario(usuario.getId(), rota.getId(), encomenda.getId());
    }

    private void limpar(Cenario cenario) {
        encomendaRepository.deleteById(cenario.encomendaId());
        destinoFisicoRepository.deleteAll(destinoFisicoRepository.findAllByRotaId(cenario.rotaId()));
        rotaRepository.deleteById(cenario.rotaId());
        usuarioRepository.deleteById(cenario.usuarioId());
    }

    private record Cenario(UUID usuarioId, UUID rotaId, UUID encomendaId) {
    }
}
