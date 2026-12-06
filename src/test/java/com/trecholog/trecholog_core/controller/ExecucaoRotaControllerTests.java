package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.optimization.OtimizacaoRotaRequest;
import com.trecholog.trecholog_core.enums.StatusDestinoFisico;
import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.model.Usuario;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import com.trecholog.trecholog_core.repository.UsuarioRepository;
import com.trecholog.trecholog_core.service.AgrupamentoDestinoService;
import com.trecholog.trecholog_core.service.ExecucaoRotaService;
import com.trecholog.trecholog_core.service.OsrmRouteService;
import com.trecholog.trecholog_core.service.OtimizacaoRotaService;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.trecholog.trecholog_core.support.EncomendaFixture.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExecucaoRotaControllerTests {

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
    static void encerrarServidor() {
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
    private OtimizacaoRotaService otimizacaoRotaService;
    @Autowired
    private ExecucaoRotaService execucaoRotaService;
    @MockitoSpyBean
    private OsrmRouteService osrmRouteService;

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
        }).when(osrmRouteService).consultar(any(), anyString());
    }

    @AfterEach
    void limpar() {
        reset(destinoFisicoRepository, osrmRouteService);
        for (UUID rotaId : rotasCriadas) {
            encomendaRepository.deleteAll(encomendaRepository.findAllByRotaId(rotaId));
            destinoFisicoRepository.deleteAll(destinoFisicoRepository.findAllByRotaId(rotaId));
            rotaRepository.deleteById(rotaId);
        }
        usuarioRepository.deleteById(usuarioId);
    }

    @Test
    void deveExecutarRotaCompletaComParadaConcluidaENaoRealizadaEPreservarOriginais() throws Exception {
        UUID rotaId = criarRota(3, true);
        var originais = encomendaRepository.findAllByRotaId(rotaId);
        var paradas = destinoFisicoRepository.findAllByRotaId(rotaId);
        UUID primeira = paradas.stream().filter(destino -> "1".equals(destino.getNumero())).findFirst().orElseThrow().getId();
        UUID segunda = paradas.stream().filter(destino -> "2".equals(destino.getNumero())).findFirst().orElseThrow().getId();
        UUID terceira = paradas.stream().filter(destino -> "3".equals(destino.getNumero())).findFirst().orElseThrow().getId();

        otimizada(rotaId, usuarioId).andExpect(status().isOk())
                .andExpect(jsonPath("$.paradas.length()").value(3))
                .andExpect(jsonPath("$.paradas[0].quantidadeEncomendas").value(2))
                .andExpect(jsonPath("$.paradas[0].linkNavegacao").isString())
                .andExpect(jsonPath("$.trajeto.geometria.type").value("MultiLineString"))
                .andExpect(jsonPath("$.erroTrajeto").doesNotExist());
        iniciar(rotaId, usuarioId).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.quantidadeEncomendas").value(4));

        concluir(primeira, usuarioId).andExpect(status().isOk())
                .andExpect(jsonPath("$.paradasConcluidas").value(1))
                .andExpect(jsonPath("$.encomendasConcluidas").value(2));
        naoRealizar(segunda, usuarioId, "  Destinatário ausente  ").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.paradasNaoRealizadas").value(1))
                .andExpect(jsonPath("$.encomendasNaoRealizadas").value(1));
        concluir(terceira, usuarioId).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.percentualResolvido").value(100.0))
                .andExpect(jsonPath("$.paradasPendentes").value(0))
                .andExpect(jsonPath("$.proximaParadaId").doesNotExist());

        var rota = rotaRepository.findById(rotaId).orElseThrow();
        assertThat(rota.getDataInicio()).isNotNull();
        assertThat(rota.getDataConclusao()).isAfterOrEqualTo(rota.getDataInicio());
        assertThat(destinoFisicoRepository.findById(segunda).orElseThrow().getMotivoNaoRealizacao()).isEqualTo("Destinatário ausente");
        for (var original : originais) {
            assertThat(encomendaRepository.findById(original.getId()).orElseThrow()).usingRecursiveComparison().isEqualTo(original);
        }
    }

    @Test
    void deveReutilizarTrajetoMesmoDepoisDeAtualizarExecucao() throws Exception {
        UUID rotaId = criarRota(2, true);
        otimizada(rotaId, usuarioId).andExpect(status().isOk());
        long consultas = chamadasRoute();
        String cache = rotaRepository.findById(rotaId).orElseThrow().getTrajetoRoteado();
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        concluir(primeiraParada(rotaId), usuarioId).andExpect(status().isOk());
        SERVIDOR.responder(503, "{}");

        otimizada(rotaId, usuarioId).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.trajeto.geometria.coordinates").isArray());
        assertThat(chamadasRoute()).isEqualTo(consultas);
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getTrajetoRoteado()).isEqualTo(cache);
    }

    @Test
    void devePermitirExecucaoEConsultaDaSequenciaQuandoOsrmEstiverIndisponivel() throws Exception {
        UUID rotaId = criarRota(2, true);
        SERVIDOR.responder(503, "<html>indisponivel</html>");

        otimizada(rotaId, usuarioId).andExpect(status().isOk())
                .andExpect(jsonPath("$.paradas.length()").value(2))
                .andExpect(jsonPath("$.trajeto").doesNotExist())
                .andExpect(jsonPath("$.erroTrajeto").isString());
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getTrajetoRoteado()).isNull();
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        concluir(primeiraParada(rotaId), usuarioId).andExpect(status().isOk());
    }

    @Test
    void devePersistirTodosOsBlocosDoTrajeto() throws Exception {
        UUID rotaId = criarRota(6, true);
        long antes = chamadasRoute();

        otimizada(rotaId, usuarioId).andExpect(status().isOk())
                .andExpect(jsonPath("$.trajeto.geometria.coordinates.length()").value(2))
                .andExpect(jsonPath("$.paradas.length()").value(6));
        assertThat(chamadasRoute() - antes).isEqualTo(2);
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getTrajetoRoteado()).isNotBlank();
    }

    @Test
    void deveDescartarCacheQuandoRotaForReotimizada() throws Exception {
        UUID rotaId = criarRota(2, true);
        otimizada(rotaId, usuarioId).andExpect(status().isOk());
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getTrajetoRoteado()).isNotNull();

        otimizacaoRotaService.otimizar(rotaId, usuarioId, new OtimizacaoRotaRequest( -23.5, -46.1));
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getTrajetoRoteado()).isNull();
        long antes = chamadasRoute();
        otimizada(rotaId, usuarioId).andExpect(status().isOk());
        assertThat(chamadasRoute()).isGreaterThan(antes);
    }

    @Test
    void deveRejeitarTrajetoCalculadoSobreSequenciaAlteradaDuranteChamada() throws Exception {
        UUID rotaId = criarRota(2, true);
        aposConsulta = () -> otimizacaoRotaService.otimizar(rotaId, usuarioId, new OtimizacaoRotaRequest( -23.5, -46.1));

        otimizada(rotaId, usuarioId).andExpect(status().isConflict());
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getTrajetoRoteado()).isNull();
    }

    @Test
    void deveRecalcularCacheCorrompidoSemPerderSequencia() throws Exception {
        UUID rotaId = criarRota(2, true);
        Rota rota = rotaRepository.findById(rotaId).orElseThrow();
        rota.setTrajetoRoteado("{");
        rotaRepository.saveAndFlush(rota);

        otimizada(rotaId, usuarioId).andExpect(status().isOk()).andExpect(jsonPath("$.trajeto.geometria.type").value("MultiLineString"));
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getTrajetoRoteado()).isNotEqualTo("{");
    }

    @Test
    void devePreservarDatasEContagensAoRepetirOperacoes() throws Exception {
        UUID rotaId = criarRota(1, true);
        UUID paradaId = primeiraParada(rotaId);
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        Instant inicio = rotaRepository.findById(rotaId).orElseThrow().getDataInicio();
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getDataInicio()).isEqualTo(inicio);
        concluir(paradaId, usuarioId).andExpect(status().isOk());
        var finalizada = rotaRepository.findById(rotaId).orElseThrow();

        concluir(paradaId, usuarioId).andExpect(status().isOk()).andExpect(jsonPath("$.paradasConcluidas").value(1));
        assertThat(rotaRepository.findById(rotaId).orElseThrow()).usingRecursiveComparison().isEqualTo(finalizada);
        iniciar(rotaId, usuarioId).andExpect(status().isConflict());
        naoRealizar(paradaId, usuarioId, "Outro motivo").andExpect(status().isConflict());
    }

    @Test
    void deveAceitarRepeticaoDaNaoRealizacaoMasRecusarMudancaDeMotivo() throws Exception {
        UUID rotaId = criarRota(1, true);
        UUID paradaId = primeiraParada(rotaId);
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        naoRealizar(paradaId, usuarioId, "Ausente").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONCLUIDA"));
        naoRealizar(paradaId, usuarioId, "  Ausente  ").andExpect(status().isOk()).andExpect(jsonPath("$.paradasNaoRealizadas").value(1));
        naoRealizar(paradaId, usuarioId, "Recusou").andExpect(status().isConflict());
        concluir(paradaId, usuarioId).andExpect(status().isConflict());
    }

    @Test
    void naoDeveResolverParadaAntesDeIniciarNemIniciarSemOtimizacao() throws Exception {
        UUID rotaId = criarRota(1, false);
        iniciar(rotaId, usuarioId).andExpect(status().isConflict());
        concluir(primeiraParada(rotaId), usuarioId).andExpect(status().isConflict());
        otimizada(rotaId, usuarioId).andExpect(status().isConflict());
    }

    @Test
    void deveConsultarProgressoAntesDeAgruparSemConsiderarRotaConcluida() throws Exception {
        UUID rotaId = criarRotaSemAgrupar(2);
        mockMvc.perform(get("/api/rotas/{id}/progresso", rotaId).with(como(usuarioId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.quantidadeParadas").value(0)).andExpect(jsonPath("$.percentualResolvido").value(0.0))
                .andExpect(jsonPath("$.encomendasPendentes").value(3));
        assertThat(SERVIDOR.requisicoes()).isEmpty();
    }

    @Test
    void deveImpedirAcessoDeOutroUsuarioEmTodosOsEndpoints() throws Exception {
        UUID rotaId = criarRota(1, true);
        UUID parada = primeiraParada(rotaId);
        UUID outro = UUID.randomUUID();
        long antes = SERVIDOR.requisicoes().size();
        otimizada(rotaId, outro).andExpect(status().isNotFound());
        iniciar(rotaId, outro).andExpect(status().isNotFound());
        concluir(parada, outro).andExpect(status().isNotFound());
        naoRealizar(parada, outro, "Ausente").andExpect(status().isNotFound());
        mockMvc.perform(get("/api/rotas/{id}/progresso", rotaId).with(como(outro))).andExpect(status().isNotFound());
        assertThat(SERVIDOR.requisicoes()).hasSize((int) antes);
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getStatus()).isEqualTo(StatusRota.PENDENTE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void deveRecusarMotivoVazioOuMuitoLongo(String motivo) throws Exception {
        UUID rotaId = criarRota(1, true);
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        naoRealizar(primeiraParada(rotaId), usuarioId, motivo).andExpect(status().isBadRequest());
        assertThat(destinoFisicoRepository.findById(primeiraParada(rotaId)).orElseThrow().getStatus()).isEqualTo(StatusDestinoFisico.PENDENTE);
    }

    @Test
    void deveRecusarMotivoMuitoLongo() throws Exception {
        UUID rotaId = criarRota(1, true);
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        naoRealizar(primeiraParada(rotaId), usuarioId, "x".repeat(1001)).andExpect(status().isBadRequest());
        assertThat(destinoFisicoRepository.findById(primeiraParada(rotaId)).orElseThrow().getStatus()).isEqualTo(StatusDestinoFisico.PENDENTE);
    }

    @Test
    void deveValidarParametrosECorposObrigatorios() throws Exception {
        UUID id = UUID.randomUUID();
        mockMvc.perform(get("/api/rotas/{id}/progresso", "invalido")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/rotas/{id}/otimizada", "invalido")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/rotas/{id}/iniciar", "invalido").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/paradas/{id}/nao-realizada", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuarioId\":\"" + usuarioId + "\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void deveReverterParadaEConclusaoDaRotaSePersistenciaFalhar() throws Exception {
        UUID rotaId = criarRota(1, true);
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        doThrow(new DataIntegrityViolationException("falha simulada")).when(destinoFisicoRepository).flush();

        concluir(primeiraParada(rotaId), usuarioId).andExpect(status().isInternalServerError());

        var rota = rotaRepository.findById(rotaId).orElseThrow();
        assertThat(rota.getStatus()).isEqualTo(StatusRota.EM_ANDAMENTO);
        assertThat(rota.getDataConclusao()).isNull();
        assertThat(destinoFisicoRepository.findById(primeiraParada(rotaId)).orElseThrow().getStatus()).isEqualTo(StatusDestinoFisico.PENDENTE);
    }

    @Test
    void deveSerializarConfirmacoesSimultaneasSemPerderAConclusaoDaRota() throws Exception {
        UUID rotaId = criarRota(2, true);
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        var paradas = destinoFisicoRepository.findAllByRotaId(rotaId);
        var inicio = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var primeira = executor.submit(() -> {
                inicio.await();
                return execucaoRotaService.concluir(paradas.getFirst().getId(), usuarioId);
            });
            var segunda = executor.submit(() -> {
                inicio.await();
                return execucaoRotaService.concluir(paradas.getLast().getId(), usuarioId);
            });
            inicio.countDown();
            primeira.get(15, TimeUnit.SECONDS);
            segunda.get(15, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
        var progresso = execucaoRotaService.consultarProgresso(rotaId, usuarioId);
        assertThat(progresso.status()).isEqualTo(StatusRota.CONCLUIDA);
        assertThat(progresso.paradasConcluidas()).isEqualTo(2);
        assertThat(progresso.encomendasConcluidas()).isEqualTo(3);
        assertThat(progresso.percentualResolvido()).isEqualTo(100);
    }

    @Test
    void deveImpedirReotimizacaoDuranteExecucao() throws Exception {
        UUID rotaId = criarRota(1, true);
        iniciar(rotaId, usuarioId).andExpect(status().isOk());
        mockMvc.perform(post("/api/rotas/{id}/otimizar", rotaId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"latitudeOrigem\":-23.5,\"longitudeOrigem\":-46.0}"))
                .andExpect(status().isConflict());
    }

    private ResultActions otimizada(UUID rotaId, UUID usuario) throws Exception {
        return mockMvc.perform(get("/api/rotas/{id}/otimizada", rotaId).with(como(usuario)));
    }

    private ResultActions iniciar(UUID rotaId, UUID usuario) throws Exception {
        return mockMvc.perform(post("/api/rotas/{id}/iniciar", rotaId).contentType(MediaType.APPLICATION_JSON).with(como(usuario)));
    }

    private ResultActions concluir(UUID paradaId, UUID usuario) throws Exception {
        return mockMvc.perform(patch("/api/paradas/{id}/concluir", paradaId).contentType(MediaType.APPLICATION_JSON).with(como(usuario)));
    }

    private ResultActions naoRealizar(UUID paradaId, UUID usuario, String motivo) throws Exception {
        return mockMvc.perform(patch("/api/paradas/{id}/nao-realizada", paradaId).with(como(usuario))
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"" + motivo + "\"}"));
    }

    private UUID primeiraParada(UUID rotaId) {
        return destinoFisicoRepository.findAllByRotaId(rotaId).getFirst().getId();
    }

    private long chamadasRoute() {
        return SERVIDOR.requisicoes().stream().filter(requisicao -> requisicao.uri().getPath().startsWith("/route/")).count();
    }

    private UUID criarRota(int quantidade, boolean otimizar) {
        UUID rotaId = criarRotaSemAgrupar(quantidade);
        agrupamentoDestinoService.agrupar(rotaId, usuarioId);
        if (otimizar) {
            otimizacaoRotaService.otimizar(rotaId, usuarioId, new OtimizacaoRotaRequest( -23.5, -46.0));
        }
        return rotaId;
    }

    private UUID criarRotaSemAgrupar(int quantidade) {
        Rota rota = new Rota();
        rota.setUsuarioId(usuarioId);
        rota.setNome("Rota teste fase 7");
        UUID rotaId = rotaRepository.saveAndFlush(rota).getId();
        rotasCriadas.add(rotaId);
        for (int indice = 1; indice <= quantidade; indice++) {
            encomenda(rotaId, "BR" + indice, indice, Integer.toString(indice), Integer.toString(quantidade - indice + 1));
        }
        if (quantidade > 0) {
            encomenda(rotaId, "BR-EXTRA", 1, Integer.toString(quantidade + 1), "99");
        }
        return rotaId;
    }

    private void encomenda(UUID rotaId, String codigo, int numero, String sequencia, String stop) {
        Encomenda encomenda = nova(codigo, "Rua X, " + numero);
        encomenda.setRotaId(rotaId);
        encomenda.setSequenceOriginal(sequencia);
        encomenda.setStopOriginal(stop);
        encomenda.setLatitudeOriginal("-23.55");
        encomenda.setLongitudeOriginal(Double.toString(-46.60 - numero * 0.001));
        encomendaRepository.saveAndFlush(encomenda);
    }
}
