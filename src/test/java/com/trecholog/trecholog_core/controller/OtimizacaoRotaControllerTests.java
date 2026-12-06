package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.geocoding.ResultadoGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.model.Usuario;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import com.trecholog.trecholog_core.repository.UsuarioRepository;
import com.trecholog.trecholog_core.service.AgrupamentoDestinoService;
import com.trecholog.trecholog_core.service.OsrmTableService;
import com.trecholog.trecholog_core.service.PersistenciaGeocodificacaoService;
import com.trecholog.trecholog_core.support.OsrmServidorFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.context.WebApplicationContext;
import static com.trecholog.trecholog_core.support.AutenticacaoFixture.como;
import static com.trecholog.trecholog_core.support.AutenticacaoFixture.mockMvcAutenticado;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.trecholog.trecholog_core.support.EncomendaFixture.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OtimizacaoRotaControllerTests {

    private static final OsrmServidorFixture SERVIDOR = new OsrmServidorFixture();

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry registry) {
        registry.add("integracoes.osrm.habilitado", () -> true);
        registry.add("integracoes.osrm.url-base", () -> SERVIDOR.url().toString());
        registry.add("integracoes.osrm.user-agent", () -> "Trecholog-Test/1.0");
        registry.add("integracoes.osrm.intervalo-requisicoes", () -> "0ms");
        registry.add("integracoes.osrm.max-coordenadas-por-consulta", () -> "4");
        registry.add("integracoes.osrm.max-destinos", () -> "8");
    }

    @AfterAll
    static void encerrar() {
        SERVIDOR.close();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RotaRepository rotaRepository;
    @Autowired
    private EncomendaRepository encomendaRepository;
    @MockitoSpyBean
    private DestinoFisicoRepository destinoFisicoRepository;
    @Autowired
    private AgrupamentoDestinoService agrupamentoDestinoService;
    @Autowired
    private PersistenciaGeocodificacaoService persistenciaGeocodificacaoService;
    @MockitoSpyBean
    private OsrmTableService osrmTableService;

    private UUID usuarioId;
    private final List<UUID> rotasCriadas = new ArrayList<>();
    private Runnable aposConsulta = () -> {};

    @BeforeEach
    void preparar() {
        SERVIDOR.reiniciar();
        aposConsulta = () -> {};
        Usuario usuario = new Usuario();
        usuario.setNome("Entregador teste");
        usuario.setEmail(UUID.randomUUID() + "@example.com");
        usuario.setSenha("hash-apenas-para-teste");
        usuarioId = usuarioRepository.saveAndFlush(usuario).getId();
        mockMvc = mockMvcAutenticado(context, usuarioId);
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            var resultado = invocation.callRealMethod();
            aposConsulta.run();
            return resultado;
        }).when(osrmTableService).consultar(any());
    }

    @AfterEach
    void limpar() {
        reset(destinoFisicoRepository, osrmTableService);
        for (UUID rotaId : rotasCriadas) {
            encomendaRepository.deleteAll(encomendaRepository.findAllByRotaId(rotaId));
            destinoFisicoRepository.deleteAll(destinoFisicoRepository.findAllByRotaId(rotaId));
            rotaRepository.deleteById(rotaId);
        }
        usuarioRepository.deleteById(usuarioId);
    }

    @Test
    void devePersistirSequenciaTotaisEComparacaoSemAlterarDadosOriginais() throws Exception {
        Rota rota = criarRota(3, true);
        var originais = encomendaRepository.findAllByRotaId(rota.getId());

        otimizar(rota.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.paradas.length()").value(3))
                .andExpect(jsonPath("$.comparacaoDisponivel").value(true))
                .andExpect(jsonPath("$.economiaTempoSegundos").isNumber())
                .andExpect(jsonPath("$.perfil").value("driving"))
                .andExpect(jsonPath("$.atribuicao").value("OSRM / © OpenStreetMap contributors (ODbL)"));

        var salva = rotaRepository.findById(rota.getId()).orElseThrow();
        var destinos = destinoFisicoRepository.findAllByRotaId(rota.getId());
        assertThat(salva.getLatitudeOrigem()).isEqualTo(-23.5);
        assertThat(salva.getLongitudeOrigem()).isEqualTo(-46.0);
        assertThat(salva.getDataOtimizacao()).isNotNull();
        assertThat(salva.getStatus()).isEqualTo(StatusRota.PENDENTE);
        assertThat(salva.getDuracaoEstimada()).isLessThanOrEqualTo(salva.getDuracaoOriginalEstimada());
        assertThat(destinos).extracting(DestinoFisico::getOrdemOtimizada).containsExactlyInAnyOrder(1, 2, 3);
        assertThat(destinos.stream().mapToDouble(DestinoFisico::getTempoEstimadoSegundos).sum())
                .isCloseTo(salva.getDuracaoEstimada(), within(0.000001));
        for (Encomenda original : originais) {
            var atual = encomendaRepository.findById(original.getId()).orElseThrow();
            assertThat(atual).usingRecursiveComparison().isEqualTo(original);
        }
        assertThat(SERVIDOR.requisicoes()).hasSize(1);
    }

    @Test
    void deveReotimizarComNovaOrigemSemDuplicarDestinos() throws Exception {
        Rota rota = criarRota(3, true);
        otimizar(rota.getId()).andExpect(status().isOk());
        long versao = rotaRepository.findById(rota.getId()).orElseThrow().getVersao();

        solicitar(rota.getId(), usuarioId, -23.6, -46.1).andExpect(status().isOk());

        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).hasSize(3);
        assertThat(encomendaRepository.findAllByRotaId(rota.getId())).hasSize(3);
        var salva = rotaRepository.findById(rota.getId()).orElseThrow();
        assertThat(salva.getLongitudeOrigem()).isEqualTo(-46.1);
        assertThat(salva.getVersao()).isGreaterThan(versao);
    }

    @Test
    void devePreservarOtimizacaoAnteriorQuandoMatrizTiverTrechoInacessivel() throws Exception {
        Rota rota = criarRota(1, true);
        otimizar(rota.getId()).andExpect(status().isOk());
        var anterior = rotaRepository.findById(rota.getId()).orElseThrow();
        var destinosAnteriores = destinoFisicoRepository.findAllByRotaId(rota.getId());
        SERVIDOR.responder(200, "{\"code\":\"Ok\",\"durations\":[[0,null],[1,0]],\"distances\":[[0,1],[1,0]]}");

        solicitar(rota.getId(), usuarioId, -24, -47).andExpect(status().isUnprocessableContent());

        assertThat(rotaRepository.findById(rota.getId()).orElseThrow()).usingRecursiveComparison().isEqualTo(anterior);
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).usingRecursiveComparison().isEqualTo(destinosAnteriores);
    }

    @Test
    void deveReverterTodasAsAlteracoesQuandoPersistenciaFalhar() throws Exception {
        Rota rota = criarRota(3, true);
        otimizar(rota.getId()).andExpect(status().isOk());
        var anterior = rotaRepository.findById(rota.getId()).orElseThrow();
        var destinosAnteriores = destinoFisicoRepository.findAllByRotaId(rota.getId());
        doThrow(new DataIntegrityViolationException("falha simulada")).when(destinoFisicoRepository).flush();

        solicitar(rota.getId(), usuarioId, -24, -47).andExpect(status().isInternalServerError());

        assertThat(rotaRepository.findById(rota.getId()).orElseThrow()).usingRecursiveComparison().isEqualTo(anterior);
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).usingRecursiveComparison().isEqualTo(destinosAnteriores);
    }

    @Test
    void deveRecusarResultadoCalculadoSobreDestinoAlteradoDuranteConsulta() throws Exception {
        Rota rota = criarRota(2, true);
        aposConsulta = () -> {
            var destino = destinoFisicoRepository.findAllByRotaId(rota.getId()).getFirst();
            destino.setNumero("999");
            destinoFisicoRepository.saveAndFlush(destino);
        };

        otimizar(rota.getId()).andExpect(status().isConflict());

        assertThat(rotaRepository.findById(rota.getId()).orElseThrow().getDataOtimizacao()).isNull();
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).allMatch(destino -> destino.getOrdemOtimizada() == null);
    }

    @Test
    void deveInvalidarResultadoQuandoGeocodificacaoMudarCoordenadasSemQuebrarOLote() throws Exception {
        Rota rota = criarRota(3, true);
        otimizar(rota.getId()).andExpect(status().isOk());
        var snapshots = persistenciaGeocodificacaoService.preparar(rota.getId(), usuarioId);
        for (var snapshot : snapshots) {
            var anterior = snapshot.resultadoAtual().coordenada();
            persistenciaGeocodificacaoService.persistir(usuarioId, snapshot,
                    new ResultadoGeocodificacao(StatusGeocodificacao.GEOCODIFICADO,
                            new CoordenadaGeografica(anterior.latitude() + 0.001, anterior.longitude()),
                            null, Instant.now(), "http://provedor-local", "chave-teste"));
        }

        var salva = rotaRepository.findById(rota.getId()).orElseThrow();
        assertThat(salva.getDataOtimizacao()).isNull();
        assertThat(salva.getDuracaoEstimada()).isNull();
        assertThat(salva.getDistanciaEstimada()).isNull();
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId()))
                .allMatch(destino -> destino.getOrdemOtimizada() == null && destino.getTempoEstimadoSegundos() == null);
    }

    @Test
    void naoDeveConsultarRotaDeOutroUsuario() throws Exception {
        Rota rota = criarRota(1, true);
        solicitar(rota.getId(), UUID.randomUUID(), -23, -46).andExpect(status().isNotFound());
        assertThat(SERVIDOR.requisicoes()).isEmpty();
    }

    @Test
    void naoDeveIgnorarDestinoSemCoordenadas() throws Exception {
        Rota rota = criarRota(2, true);
        var destino = destinoFisicoRepository.findAllByRotaId(rota.getId()).getFirst();
        destino.setLatitude(null);
        destino.setLongitude(null);
        destinoFisicoRepository.saveAndFlush(destino);

        otimizar(rota.getId()).andExpect(status().isUnprocessableContent());
        assertThat(SERVIDOR.requisicoes()).isEmpty();
    }

    @Test
    void naoDeveOtimizarRotaSemAgruparTodasAsEncomendas() throws Exception {
        Rota rota = criarRota(1, false);
        otimizar(rota.getId()).andExpect(status().isConflict());
        assertThat(SERVIDOR.requisicoes()).isEmpty();
    }

    @Test
    void naoDeveOtimizarRotaEmExecucao() throws Exception {
        Rota rota = criarRota(1, true);
        rota.setStatus(StatusRota.EM_ANDAMENTO);
        rotaRepository.saveAndFlush(rota);
        otimizar(rota.getId()).andExpect(status().isConflict());
        assertThat(SERVIDOR.requisicoes()).isEmpty();
    }

    @Test
    void deveRecusarRotaAcimaDoLimiteConfigurado() throws Exception {
        Rota rota = criarRota(9, true);
        otimizar(rota.getId()).andExpect(status().isUnprocessableContent());
        assertThat(SERVIDOR.requisicoes()).isEmpty();
    }

    @Test
    void deveOtimizarEmBlocosSemComparacaoQuandoSequenciaOriginalForIncompleta() throws Exception {
        Rota rota = criarRota(6, true);
        var destino = destinoFisicoRepository.findAllByRotaId(rota.getId()).getFirst();
        destino.setOrdemOriginal(null);
        destinoFisicoRepository.saveAndFlush(destino);

        otimizar(rota.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.comparacaoDisponivel").value(false))
                .andExpect(jsonPath("$.economiaTempoSegundos").doesNotExist())
                .andExpect(jsonPath("$.paradas.length()").value(6));
        assertThat(SERVIDOR.requisicoes()).hasSize(16);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"usuarioId\":\"invalido\"}",
            "{\"latitudeOrigem\":91,\"longitudeOrigem\":0}",
            "{\"latitudeOrigem\":0,\"longitudeOrigem\":-181}",
            "{\"latitudeOrigem\":null,\"longitudeOrigem\":0}",
            "{\"latitudeOrigem\":\"NaN\",\"longitudeOrigem\":0}"})
    void deveRecusarOrigemOuUsuarioInvalidos(String corpo) throws Exception {
        mockMvc.perform(post("/api/rotas/{id}/otimizar", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest());
        assertThat(SERVIDOR.requisicoes()).isEmpty();
    }

    private ResultActions otimizar(UUID rotaId) throws Exception {
        return solicitar(rotaId, usuarioId, -23.5, -46.0);
    }

    private ResultActions solicitar(UUID rotaId, UUID usuario, double latitude, double longitude) throws Exception {
        String corpo = "{\"latitudeOrigem\":" + latitude + ",\"longitudeOrigem\":" + longitude + "}";
        return mockMvc.perform(post("/api/rotas/{id}/otimizar", rotaId).with(como(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private Rota criarRota(int quantidade, boolean agrupar) {
        Rota rota = new Rota();
        rota.setUsuarioId(usuarioId);
        rota.setNome("Rota teste fase 6");
        rota = rotaRepository.saveAndFlush(rota);
        rotasCriadas.add(rota.getId());
        for (int indice = 1; indice <= quantidade; indice++) {
            Encomenda encomenda = nova("BR" + indice, "Rua X, " + indice);
            encomenda.setRotaId(rota.getId());
            encomenda.setSequenceOriginal(Integer.toString(indice));
            encomenda.setStopOriginal(Integer.toString(quantidade - indice + 1));
            encomenda.setLatitudeOriginal("-23.55");
            encomenda.setLongitudeOriginal(Double.toString(-46.60 - indice * 0.001));
            encomendaRepository.saveAndFlush(encomenda);
        }
        if (agrupar) {
            agrupamentoDestinoService.agrupar(rota.getId(), usuarioId);
        }
        return rotaRepository.findById(rota.getId()).orElseThrow();
    }
}
