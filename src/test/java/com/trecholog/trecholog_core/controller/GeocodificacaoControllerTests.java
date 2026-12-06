package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.model.Usuario;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import com.trecholog.trecholog_core.repository.UsuarioRepository;
import com.trecholog.trecholog_core.service.AgrupamentoDestinoService;
import com.trecholog.trecholog_core.service.NominatimService;
import com.trecholog.trecholog_core.support.NominatimServidorFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.trecholog.trecholog_core.support.EncomendaFixture.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GeocodificacaoControllerTests {

    private static final NominatimServidorFixture SERVIDOR = new NominatimServidorFixture();

    @DynamicPropertySource
    static void configurarNominatim(DynamicPropertyRegistry registry) {
        registry.add("integracoes.nominatim.habilitado", () -> true);
        registry.add("integracoes.nominatim.url-base", () -> SERVIDOR.url().toString());
        registry.add("integracoes.nominatim.user-agent", () -> "Trecholog-Test/1.0");
        registry.add("integracoes.nominatim.intervalo-requisicoes", () -> "0ms");
    }

    @AfterAll
    static void encerrarServidor() {
        SERVIDOR.close();
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RotaRepository rotaRepository;
    @MockitoSpyBean
    private DestinoFisicoRepository destinoFisicoRepository;
    @Autowired
    private EncomendaRepository encomendaRepository;
    @Autowired
    private AgrupamentoDestinoService agrupamentoDestinoService;
    @MockitoSpyBean
    private NominatimService nominatimService;

    private UUID usuarioId;
    private final List<UUID> rotasCriadas = new ArrayList<>();

    @BeforeEach
    void preparar() {
        SERVIDOR.reiniciar();
        Usuario usuario = new Usuario();
        usuario.setNome("Entregador de teste");
        usuario.setEmail(UUID.randomUUID() + "@example.com");
        usuario.setSenha("hash-apenas-para-teste");
        usuarioId = usuarioRepository.saveAndFlush(usuario).getId();
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return invocation.callRealMethod();
        }).when(nominatimService).consultar(any());
    }

    @AfterEach
    void limparDados() {
        for (UUID rotaId : rotasCriadas) {
            encomendaRepository.deleteAll(encomendaRepository.findAllByRotaId(rotaId));
            destinoFisicoRepository.deleteAll(destinoFisicoRepository.findAllByRotaId(rotaId));
            rotaRepository.deleteById(rotaId);
        }
        usuarioRepository.deleteById(usuarioId);
    }

    @Test
    void devePriorizarCoordenadasOriginaisSemConsultarProvedor() throws Exception {
        Rota rota = criarRota();
        var encomenda = nova("BR001", "Rua X, 120");
        encomenda.setRotaId(rota.getId());
        encomenda.setLatitudeOriginal("-23,5500000");
        encomenda.setLongitudeOriginal("-46.6300000");
        encomendaRepository.saveAndFlush(encomenda);
        agrupamentoDestinoService.agrupar(rota.getId(), usuarioId);
        solicitar(rota).andExpect(status().isOk())
                .andExpect(jsonPath("$.destinosComCoordenadas").value(1))
                .andExpect(jsonPath("$.destinos[0].status").value("COORDENADAS_ORIGINAIS"));
        assertThat(SERVIDOR.requisicoes()).isEmpty();
        assertThat(encomendaRepository.findById(encomenda.getId()).orElseThrow().getLatitudeOriginal()).isEqualTo("-23,5500000");
    }

    @Test
    void devePersistirResultadoSemAlterarOriginaisOuOtimizar() throws Exception {
        Rota rota = criarAgrupada("Rua X, 120");
        solicitar(rota).andExpect(status().isOk()).andExpect(jsonPath("$.destinosSemCoordenadas").value(0))
                .andExpect(jsonPath("$.destinos[0].status").value("GEOCODIFICADO"))
                .andExpect(jsonPath("$.destinos[0].atribuicao").isNotEmpty());
        var destino = destino(rota);
        assertThat(destino.getLatitude()).isEqualTo(-23.55);
        assertThat(destino.getLongitude()).isEqualTo(-46.63);
        assertThat(destino.getOrdemOtimizada()).isNull();
        assertThat(destino.getDataGeocodificacao()).isNotNull();
        assertThat(SERVIDOR.requisicoes()).hasSize(1);
        var encomenda = encomendaRepository.findAllByRotaId(rota.getId()).getFirst();
        assertThat(encomenda.getLatitudeOriginal()).isEqualTo("-");
        assertThat(encomenda.getEnderecoOriginal()).isEqualTo("Rua X, 120");
        mockMvc.perform(get("/api/rotas/{id}/destinos", rota.getId()).param("usuarioId", usuarioId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destinos[0].geocodificacao.status").value("GEOCODIFICADO"));
    }

    @Test
    void deveReutilizarResultadoPersistidoSemNovaConsultaOuMudancaDeData() throws Exception {
        Rota rota = criarAgrupada("Rua X, 120");
        solicitar(rota).andExpect(status().isOk());
        var anterior = destino(rota);
        solicitar(rota).andExpect(status().isOk());
        var posterior = destino(rota);
        assertThat(SERVIDOR.requisicoes()).hasSize(1);
        assertThat(posterior.getDataGeocodificacao()).isEqualTo(anterior.getDataGeocodificacao());
        assertThat(posterior.getVersao()).isEqualTo(anterior.getVersao());
    }

    @Test
    void deveReutilizarCacheDoImovelSemConsolidarUnidadesDiferentes() throws Exception {
        Rota rota = criarAgrupada("Rua X, 120, Casa", "Rua X, 120, Apartamento 201");
        solicitar(rota).andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeDestinos").value(2))
                .andExpect(jsonPath("$.destinosComCoordenadas").value(2));
        assertThat(SERVIDOR.requisicoes()).hasSize(1);
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).hasSize(2);
        assertThat(encomendaRepository.findAllByRotaId(rota.getId()))
                .extracting(encomenda -> encomenda.getDestinoFisicoId()).doesNotHaveDuplicates();
    }

    @Test
    void deveUsarCacheEntreRotasComMesmoEndereco() throws Exception {
        Rota primeira = criarAgrupada("Rua X, 120");
        solicitar(primeira).andExpect(status().isOk());
        Rota segunda = criarAgrupada("Rua X, 120");
        solicitar(segunda).andExpect(status().isOk()).andExpect(jsonPath("$.destinosComCoordenadas").value(1));
        assertThat(SERVIDOR.requisicoes()).hasSize(1);
    }

    @Test
    void devePreservarEnderecoNaoEncontradoESinalizarCorrecaoComCacheTemporario() throws Exception {
        SERVIDOR.responder(200, "[]");
        Rota rota = criarAgrupada("Rua X, 120");
        solicitar(rota).andExpect(status().isOk())
                .andExpect(jsonPath("$.destinosSemCoordenadas").value(1))
                .andExpect(jsonPath("$.destinos[0].status").value("NAO_ENCONTRADO"))
                .andExpect(jsonPath("$.destinos[0].necessitaCorrecao").value(true));
        solicitar(rota).andExpect(status().isOk());
        assertThat(SERVIDOR.requisicoes()).hasSize(1);
        assertThat(encomendaRepository.findAllByRotaId(rota.getId())).hasSize(1);
        assertThat(destino(rota).getErroGeocodificacao()).isNotBlank();
    }

    @Test
    void deveRenovarCacheNegativoSomenteAposExpiracao() throws Exception {
        SERVIDOR.responder(200, "[]");
        Rota rota = criarAgrupada("Rua X, 120");
        solicitar(rota).andExpect(status().isOk());
        var destino = destino(rota);
        destino.setDataGeocodificacao(Instant.now().minusSeconds(7200));
        destinoFisicoRepository.saveAndFlush(destino);
        solicitar(rota).andExpect(status().isOk());
        solicitar(rota).andExpect(status().isOk());
        assertThat(SERVIDOR.requisicoes()).hasSize(2);
        assertThat(destino(rota).getDataGeocodificacao()).isAfter(Instant.now().minusSeconds(60));
    }

    @Test
    void deveInterromperConsultasAposFalhaDoProvedorSemDescartarDestinos() throws Exception {
        SERVIDOR.responder(503, "{}");
        Rota rota = criarAgrupada("Rua X, 120", "Rua X, 121");
        solicitar(rota).andExpect(status().isOk()).andExpect(jsonPath("$.destinosSemCoordenadas").value(2));
        assertThat(SERVIDOR.requisicoes()).hasSize(1);
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).hasSize(2)
                .allSatisfy(destino -> {
                    assertThat(destino.getStatusGeocodificacao()).isEqualTo(StatusGeocodificacao.FALHA);
                    assertThat(destino.getErroGeocodificacao()).isNotBlank();
                });
        assertThat(encomendaRepository.findAllByRotaId(rota.getId())).hasSize(2);
    }

    @Test
    void deveManterCoordenadasExistentesSemConsultarProvedor() throws Exception {
        Rota rota = criarAgrupada("Rua X, 120");
        var destino = destino(rota);
        destino.setLatitude(-23.5);
        destino.setLongitude(-46.6);
        destinoFisicoRepository.saveAndFlush(destino);
        solicitar(rota).andExpect(status().isOk()).andExpect(jsonPath("$.destinos[0].status").value("COORDENADAS_EXISTENTES"));
        assertThat(SERVIDOR.requisicoes()).isEmpty();
        assertThat(destino(rota).getLatitude()).isEqualTo(-23.5);
    }

    @Test
    void naoDeveConsultarEnderecoSemNumeroNemApagarRevisaoDoAgrupamento() throws Exception {
        Rota rota = criarAgrupada("Rua X, s/n");
        String motivo = destino(rota).getMotivoRevisao();
        solicitar(rota).andExpect(status().isOk())
                .andExpect(jsonPath("$.destinos[0].status").value("REVISAO_NECESSARIA"));
        assertThat(SERVIDOR.requisicoes()).isEmpty();
        assertThat(destino(rota).isNecessitaRevisao()).isTrue();
        assertThat(destino(rota).getMotivoRevisao()).isEqualTo(motivo);
    }

    @Test
    void deveDescartarRespostaAtrasadaSeDestinoForAlterado() throws Exception {
        Rota rota = criarAgrupada("Rua X, 120");
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            var destino = destino(rota);
            destino.setComplemento("casa corrigida");
            destinoFisicoRepository.saveAndFlush(destino);
            return invocation.callRealMethod();
        }).when(nominatimService).consultar(any());
        solicitar(rota).andExpect(status().isConflict());
        assertThat(destino(rota).getLatitude()).isNull();
        assertThat(destino(rota).getComplemento()).isEqualTo("casa corrigida");
    }

    @Test
    void deveValidarPropriedadeAgrupamentoEStatusDaRota() throws Exception {
        Rota rota = criarRota();
        solicitar(rota).andExpect(status().isConflict());
        mockMvc.perform(post("/api/rotas/{id}/geocodificar", rota.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isNotFound());
        rota.setStatus(StatusRota.EM_ANDAMENTO);
        rotaRepository.saveAndFlush(rota);
        solicitar(rota).andExpect(status().isConflict());
        assertThat(SERVIDOR.requisicoes()).isEmpty();
    }

    @Test
    void deveTratarEntradaInvalidaEFormatoHttpIncorreto() throws Exception {
        Rota rota = criarRota();
        mockMvc.perform(post("/api/rotas/{id}/geocodificar", rota.getId()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/rotas/{id}/geocodificar", "invalido").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":\"" + usuarioId + "\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/rotas/{id}/geocodificar", rota.getId()).contentType(MediaType.TEXT_PLAIN).content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.mensagem").value("Envie a solicitação de geocodificação em JSON com o campo 'usuarioId'."));
    }

    @Test
    void naoDeveReutilizarCacheDeOutroBairroNemAceitarResultadoIncompativel() throws Exception {
        Rota primeira = criarAgrupada("Rua X, 120");
        solicitar(primeira).andExpect(status().isOk());
        Rota segunda = criarRota();
        var encomenda = nova("BR001", "Rua X, 120");
        encomenda.setBairroOriginal("Outro bairro");
        encomenda.setRotaId(segunda.getId());
        encomendaRepository.saveAndFlush(encomenda);
        agrupamentoDestinoService.agrupar(segunda.getId(), usuarioId);
        solicitar(segunda).andExpect(status().isOk())
                .andExpect(jsonPath("$.destinos[0].status").value("REVISAO_NECESSARIA"));
        assertThat(SERVIDOR.requisicoes()).hasSize(2);
        assertThat(destino(segunda).getLatitude()).isNull();
    }

    @Test
    void deveSinalizarOriginaisConflitantesSemEscolherPrimeiraCoordenada() throws Exception {
        Rota rota = criarRota();
        DestinoFisico destino = new DestinoFisico();
        destino.setRotaId(rota.getId());
        destino.setLatitude(0.0);
        destino.setLongitude(0.0);
        destinoFisicoRepository.saveAndFlush(destino);
        for (int indice = 0; indice < 2; indice++) {
            var encomenda = nova("BR" + indice, "Rua X, 120");
            encomenda.setRotaId(rota.getId());
            encomenda.setDestinoFisicoId(destino.getId());
            encomenda.setLatitudeOriginal("0");
            encomenda.setLongitudeOriginal(indice == 0 ? "0" : "0.001");
            encomendaRepository.saveAndFlush(encomenda);
        }
        solicitar(rota).andExpect(status().isOk())
                .andExpect(jsonPath("$.destinos[0].status").value("REVISAO_NECESSARIA"))
                .andExpect(jsonPath("$.destinosSemCoordenadas").value(1));
        assertThat(SERVIDOR.requisicoes()).isEmpty();
        assertThat(encomendaRepository.findAllByRotaId(rota.getId())).hasSize(2);
    }

    @Test
    void deveDesfazerSomenteGravacaoAtualSePersistenciaFalhar() throws Exception {
        Rota rota = criarAgrupada("Rua X, 120");
        var anterior = destino(rota);
        org.mockito.Mockito.doThrow(new org.springframework.dao.DataIntegrityViolationException("Falha simulada"))
                .when(destinoFisicoRepository).flush();
        try {
            solicitar(rota).andExpect(status().isInternalServerError());
            var posterior = destino(rota);
            assertThat(posterior.getStatusGeocodificacao()).isEqualTo(StatusGeocodificacao.PENDENTE);
            assertThat(posterior.getLatitude()).isNull();
            assertThat(posterior.getVersao()).isEqualTo(anterior.getVersao());
        } finally {
            org.mockito.Mockito.reset(destinoFisicoRepository);
        }
    }

    private org.springframework.test.web.servlet.ResultActions solicitar(Rota rota) throws Exception {
        return mockMvc.perform(post("/api/rotas/{id}/geocodificar", rota.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuarioId\":\"" + usuarioId + "\"}"));
    }

    private DestinoFisico destino(Rota rota) {
        return destinoFisicoRepository.findAllByRotaId(rota.getId()).getFirst();
    }

    private Rota criarAgrupada(String... enderecos) {
        Rota rota = criarRota();
        for (int indice = 0; indice < enderecos.length; indice++) {
            var encomenda = nova("BR" + indice, enderecos[indice]);
            encomenda.setRotaId(rota.getId());
            encomenda.setLatitudeOriginal("-");
            encomenda.setLongitudeOriginal("-");
            encomendaRepository.saveAndFlush(encomenda);
        }
        agrupamentoDestinoService.agrupar(rota.getId(), usuarioId);
        return rota;
    }

    private Rota criarRota() {
        Rota rota = new Rota();
        rota.setNome("Rota de teste");
        rota.setUsuarioId(usuarioId);
        rotaRepository.saveAndFlush(rota);
        rotasCriadas.add(rota.getId());
        return rota;
    }
}
