package com.trecholog.trecholog_core.controller;

import com.jayway.jsonpath.JsonPath;
import com.trecholog.trecholog_core.dto.auth.CsrfResponse;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import com.trecholog.trecholog_core.repository.UsuarioRepository;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import com.trecholog.trecholog_core.support.NominatimServidorFixture;
import com.trecholog.trecholog_core.support.OsrmServidorFixture;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SegurancaFluxoIntegracaoTests {

    private static final OsrmServidorFixture OSRM = new OsrmServidorFixture();
    private static final NominatimServidorFixture NOMINATIM = new NominatimServidorFixture();
    private static final String SENHA = "Senha-forte-2026!";
    private static final String CSV = """
            AT ID,Sequence,Stop,SPX TN,Destination Address,Bairro,City,Zipcode/Postal code,Latitude,Longitude
            AT001,1,8,BR001,"Rua X, 120",Centro,São Paulo,01001000,-23.55,-46.63
            AT001,2,2,BR002,"Rua X, 120",Centro,São Paulo,01001000,-23.55,-46.63
            AT001,-,-,BR003,"Rua X, 121",Centro,São Paulo,01001000,-,-
            """;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry registry) {
        registry.add("integracoes.osrm.habilitado", () -> true);
        registry.add("integracoes.osrm.url-base", () -> OSRM.url().toString());
        registry.add("integracoes.osrm.intervalo-requisicoes", () -> "0ms");
        registry.add("integracoes.osrm.max-coordenadas-por-consulta", () -> "4");
        registry.add("integracoes.nominatim.habilitado", () -> true);
        registry.add("integracoes.nominatim.url-base", () -> NOMINATIM.url().toString());
        registry.add("integracoes.nominatim.intervalo-requisicoes", () -> "0ms");
    }

    @AfterAll
    static void encerrar() {
        OSRM.close();
        NOMINATIM.close();
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RotaRepository rotaRepository;
    @Autowired private EncomendaRepository encomendaRepository;
    @Autowired private DestinoFisicoRepository destinoFisicoRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final List<UUID> usuariosCriados = new ArrayList<>();

    @Test
    void deveExcluirRotaComEncomendasEDestinosESemAfetarOutraConta() throws Exception {
        Cliente dono = entrar(cadastrar());
        Cliente outro = entrar(cadastrar());
        UUID id = importar(dono, null);
        UUID outraRota = importar(outro, null);
        enviar(dono, post("/api/rotas/{id}/agrupar", id)).andExpect(status().isOk());
        assertThat(destinoFisicoRepository.findAllByRotaId(id)).isNotEmpty();
        enviar(outro, delete("/api/rotas/{id}", id)).andExpect(status().isNotFound());
        assertThat(encomendaRepository.findAllByRotaId(id)).hasSize(3);
        enviar(dono, delete("/api/rotas/{id}", id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        assertThat(rotaRepository.existsById(id)).isFalse();
        assertThat(encomendaRepository.findAllByRotaId(id)).isEmpty();
        assertThat(destinoFisicoRepository.findAllByRotaId(id)).isEmpty();
        assertThat(rotaRepository.existsById(outraRota)).isTrue();
        assertThat(encomendaRepository.findAllByRotaId(outraRota)).hasSize(3);
        enviar(dono, delete("/api/rotas/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void deveProtegerExclusaoComCsrfESessao() throws Exception {
        Cliente dono = entrar(cadastrar());
        UUID id = importar(dono, null);
        mockMvc.perform(delete("/api/rotas/{id}", id).session(dono.sessao())).andExpect(status().isForbidden());
        enviar(csrf(null), delete("/api/rotas/{id}", id)).andExpect(status().isUnauthorized());
        assertThat(rotaRepository.existsById(id)).isTrue();
    }

    @Test
    void deveRecusarExclusaoEmAndamentoEPermitirAposConclusao() throws Exception {
        Cliente dono = entrar(cadastrar());
        UUID id = importar(dono, null);
        var rota = rotaRepository.findById(id).orElseThrow();
        rota.setStatus(com.trecholog.trecholog_core.enums.StatusRota.EM_ANDAMENTO);
        rotaRepository.saveAndFlush(rota);
        enviar(dono, delete("/api/rotas/{id}", id)).andExpect(status().isConflict());
        assertThat(encomendaRepository.findAllByRotaId(id)).hasSize(3);
        rota = rotaRepository.findById(id).orElseThrow();
        rota.setStatus(com.trecholog.trecholog_core.enums.StatusRota.CONCLUIDA);
        rotaRepository.saveAndFlush(rota);
        enviar(dono, delete("/api/rotas/{id}", id)).andExpect(status().isNoContent());
        assertThat(rotaRepository.existsById(id)).isFalse();
    }

    @Test
    void deveReotimizarComOutraOrigemSemAlterarEncomendasOriginais() throws Exception {
        Cliente dono = entrar(cadastrar());
        UUID id = importar(dono, null);
        enviar(dono, post("/api/rotas/{id}/agrupar", id)).andExpect(status().isOk());
        enviar(dono, post("/api/rotas/{id}/geocodificar", id)).andExpect(status().isOk());
        enviar(dono, post("/api/rotas/{id}/otimizar", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitudeOrigem\":-23.54,\"longitudeOrigem\":-46.60}")).andExpect(status().isOk());
        enviar(dono, get("/api/rotas/{id}/otimizada", id)).andExpect(status().isOk());
        enviar(dono, post("/api/rotas/{id}/otimizar", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitudeOrigem\":-23.56,\"longitudeOrigem\":-46.64}")).andExpect(status().isOk());
        var rota = rotaRepository.findById(id).orElseThrow();
        assertThat(rota.getLatitudeOrigem()).isEqualTo(-23.56);
        assertThat(rota.getLongitudeOrigem()).isEqualTo(-46.64);
        assertThat(rota.getTrajetoRoteado()).isNull();
        assertThat(encomendaRepository.findAllByRotaId(id)).hasSize(3)
                .anySatisfy(e -> {
                    assertThat(e.getStopOriginal()).isEqualTo("8");
                    assertThat(e.getLatitudeOriginal()).isEqualTo("-23.55");
                });
    }

    @BeforeEach
    void preparar() {
        OSRM.reiniciar();
        NOMINATIM.reiniciar();
        NOMINATIM.responder(200, NominatimServidorFixture.RESPOSTA_VALIDA.replace("120", "121"));
    }

    @AfterEach
    void limpar() {
        for (UUID usuarioId : usuariosCriados) {
            for (var rota : rotaRepository.findAllByUsuarioId(usuarioId)) {
                encomendaRepository.deleteAll(encomendaRepository.findAllByRotaId(rota.getId()));
                destinoFisicoRepository.deleteAll(destinoFisicoRepository.findAllByRotaId(rota.getId()));
                rotaRepository.deleteById(rota.getId());
            }
            usuarioRepository.deleteById(usuarioId);
        }
    }

    @Test
    void deveCadastrarNormalizarEmailEGuardarSomenteHashSemAutenticarAutomaticamente() throws Exception {
        String email = "Conta" + UUID.randomUUID() + "@example.com";
        var csrf = csrf(null);
        var resposta = enviar(csrf, post("/api/auth/cadastrar").contentType(MediaType.APPLICATION_JSON)
                .content(cadastroJson(email, SENHA))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.email").value(email.toLowerCase(Locale.ROOT)))
                .andExpect(content().string(not(containsString(SENHA)))).andReturn().getResponse();
        UUID id = UUID.fromString(JsonPath.read(resposta.getContentAsString(), "$.id"));
        usuariosCriados.add(id);
        var usuario = usuarioRepository.findById(id).orElseThrow();
        assertThat(usuario.getNome()).isEqualTo("Entregador");
        assertThat(usuario.getSenha()).isNotEqualTo(SENHA).matches("\\$2[aby]\\$12\\$.*");
        assertThat(passwordEncoder.matches(SENHA, usuario.getSenha())).isTrue();
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        enviar(csrf, post("/api/auth/cadastrar").contentType(MediaType.APPLICATION_JSON).content(cadastroJson(email.toUpperCase(Locale.ROOT), SENHA)))
                .andExpect(status().isConflict());
    }

    @Test
    void deveAutenticarPersistirSessaoRenovarIdEApagarCredenciaisDoContexto() throws Exception {
        String email = cadastrar();
        MockHttpSession anonima = new MockHttpSession();
        String idAnterior = anonima.getId();
        var token = csrf(anonima);
        var resultado = enviar(token, post("/api/auth/entrar").with(request -> {
                    request.setRequestedSessionId(idAnterior);
                    request.setRequestedSessionIdValid(true);
                    return request;
                }).contentType(MediaType.APPLICATION_JSON)
                .content(loginJson(email.toUpperCase(Locale.ROOT), SENHA))).andExpect(status().isOk()).andReturn();
        var sessao = (MockHttpSession) resultado.getRequest().getSession(false);
        assertThat(sessao).isNotNull();
        assertThat(sessao.getId()).isNotEqualTo(idAnterior);
        var contexto = (SecurityContext) sessao.getAttribute("SPRING_SECURITY_CONTEXT");
        assertThat(contexto.getAuthentication().getCredentials()).isNull();
        assertThat(((UsuarioAutenticado) contexto.getAuthentication().getPrincipal()).getPassword()).isNull();
        mockMvc.perform(get("/api/auth/me").session(sessao)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.senha").doesNotExist());
    }

    @Test
    void deveRetornarMensagemGenericaParaSenhaIncorretaOuEmailInexistente() throws Exception {
        String email = cadastrar();
        var token = csrf(null);
        var existente = enviar(token, post("/api/auth/entrar").contentType(MediaType.APPLICATION_JSON)
                .content(loginJson(email, "Senha-incorreta!"))).andExpect(status().isUnauthorized()).andReturn().getResponse();
        var inexistente = enviar(token, post("/api/auth/entrar").contentType(MediaType.APPLICATION_JSON)
                .content(loginJson(UUID.randomUUID() + "@example.com", "Senha-incorreta!"))).andExpect(status().isUnauthorized()).andReturn().getResponse();
        assertThat((String) JsonPath.read(existente.getContentAsString(), "$.mensagem"))
                .isEqualTo((String) JsonPath.read(inexistente.getContentAsString(), "$.mensagem"));
        assertThat(existente.getContentAsString()).doesNotContain("senha=", "SQL", "BadCredentialsException");
    }

    @Test
    void deveEncerrarSessaoEExpirarCookies() throws Exception {
        Cliente cliente = entrar(cadastrar());
        var resposta = enviar(cliente, post("/api/auth/sair")).andExpect(status().isNoContent()).andReturn().getResponse();
        assertThat(cliente.sessao().isInvalid()).isTrue();
        assertThat(resposta.getCookie("JSESSIONID").getMaxAge()).isZero();
        assertThat(resposta.getCookie("XSRF-TOKEN").getMaxAge()).isZero();
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void deveExigirCsrfNoLoginCadastroEComandosAutenticados() throws Exception {
        String email = cadastrar();
        mockMvc.perform(post("/api/auth/entrar").contentType(MediaType.APPLICATION_JSON).content(loginJson(email, SENHA)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mockMvc.perform(post("/api/auth/cadastrar").contentType(MediaType.APPLICATION_JSON).content(cadastroJson("outro@example.com", SENHA)))
                .andExpect(status().isForbidden());
        Cliente cliente = entrar(email);
        mockMvc.perform(post("/api/rotas/{id}/iniciar", UUID.randomUUID()).session(cliente.sessao()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/sair").session(cliente.sessao())).andExpect(status().isForbidden());
    }

    @Test
    void deveRecusarTokenAntigoComCookieRenovadoAposLogin() throws Exception {
        String email = cadastrar();
        var antigo = csrf(null);
        var resultado = enviar(antigo, post("/api/auth/entrar").contentType(MediaType.APPLICATION_JSON).content(loginJson(email, SENHA)))
                .andExpect(status().isOk()).andReturn();
        var novo = csrf((MockHttpSession) resultado.getRequest().getSession(false));
        assertThat(novo.token()).isNotEqualTo(antigo.token());
        mockMvc.perform(post("/api/auth/sair").session(novo.sessao()).cookie(novo.cookie())
                .header(novo.header(), antigo.token())).andExpect(status().isForbidden());
        enviar(novo, post("/api/auth/sair")).andExpect(status().isNoContent());
    }

    @Test
    void deveExecutarFluxoCompletoComSessaoCsrfEIntegracoesHttpSimuladas() throws Exception {
        Cliente cliente = entrar(cadastrar());
        UUID rotaId = importar(cliente, null);
        enviar(cliente, get("/api/rotas")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));
        enviar(cliente, get("/api/rotas/{id}", rotaId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.encomendas.length()").value(3))
                .andExpect(jsonPath("$.encomendas[2].sequenceOriginal").value("-"));
        var agrupamento = enviar(cliente, post("/api/rotas/{id}/agrupar", rotaId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeDestinos").value(2)).andReturn().getResponse();
        UUID primeira = UUID.fromString(JsonPath.read(agrupamento.getContentAsString(), "$.destinos[0].id"));
        UUID segunda = UUID.fromString(JsonPath.read(agrupamento.getContentAsString(), "$.destinos[1].id"));
        enviar(cliente, post("/api/rotas/{id}/geocodificar", rotaId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.destinosSemCoordenadas").value(0));
        assertThat(NOMINATIM.requisicoes()).hasSize(1);
        enviar(cliente, post("/api/rotas/{id}/otimizar", rotaId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitudeOrigem\":-23.54,\"longitudeOrigem\":-46.60}")).andExpect(status().isOk());
        enviar(cliente, get("/api/rotas/{id}/otimizada", rotaId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.trajeto.geometria.type").value("MultiLineString"));
        enviar(cliente, post("/api/rotas/{id}/iniciar", rotaId)).andExpect(status().isOk());
        enviar(cliente, patch("/api/paradas/{id}/concluir", primeira)).andExpect(status().isOk());
        enviar(cliente, patch("/api/paradas/{id}/nao-realizada", segunda).contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\":\"Destinatário ausente\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONCLUIDA"));
        enviar(cliente, get("/api/rotas/{id}/progresso", rotaId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.percentualResolvido").value(100.0)).andExpect(jsonPath("$.quantidadeEncomendas").value(3));
        assertThat(encomendaRepository.findAllByRotaId(rotaId)).hasSize(3);
        assertThat(encomendaRepository.findAllByRotaId(rotaId).stream().filter(e -> e.getCodigoRastreamento().equals("BR003")).findFirst().orElseThrow()
                .getLatitudeOriginal()).isEqualTo("-");
    }

    @Test
    void deveIsolarRotasEParadasEmTodosOsEndpointsApesarDeUsuarioIdForjado() throws Exception {
        String emailA = cadastrar();
        Cliente a = entrar(emailA);
        String emailB = cadastrar();
        Cliente b = entrar(emailB);
        UUID usuarioB = usuarioRepository.findByEmailIgnoreCase(emailB).orElseThrow().getId();
        UUID rotaId = importar(a, usuarioB);
        UUID usuarioA = usuarioRepository.findByEmailIgnoreCase(emailA).orElseThrow().getId();
        assertThat(rotaRepository.findById(rotaId).orElseThrow().getUsuarioId()).isEqualTo(usuarioA);
        var agrupamento = enviar(a, post("/api/rotas/{id}/agrupar", rotaId)).andExpect(status().isOk()).andReturn().getResponse();
        String parada = JsonPath.read(agrupamento.getContentAsString(), "$.destinos[0].id");

        for (String sufixo : List.of("", "/destinos", "/progresso", "/otimizada")) {
            enviar(b, get("/api/rotas/" + rotaId + sufixo).param("usuarioId", usuarioA.toString())).andExpect(status().isNotFound());
        }
        for (String sufixo : List.of("/agrupar", "/geocodificar", "/iniciar")) {
            enviar(b, post("/api/rotas/" + rotaId + sufixo).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"usuarioId\":\"" + usuarioA + "\"}")).andExpect(status().isNotFound());
        }
        enviar(b, post("/api/rotas/{id}/otimizar", rotaId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitudeOrigem\":0,\"longitudeOrigem\":0}")).andExpect(status().isNotFound());
        enviar(b, patch("/api/paradas/{id}/concluir", parada)).andExpect(status().isNotFound());
        enviar(b, patch("/api/paradas/{id}/nao-realizada", parada).contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Ausente\"}"))
                .andExpect(status().isNotFound());
        enviar(b, get("/api/rotas").param("usuarioId", usuarioA.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0));
        enviar(a, post("/api/rotas/{id}/otimizar", rotaId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuarioId\":\"" + usuarioB + "\",\"latitudeOrigem\":0,\"longitudeOrigem\":0}")).andExpect(status().isBadRequest());
        assertThat(NOMINATIM.requisicoes()).isEmpty();
        assertThat(OSRM.requisicoes()).isEmpty();
    }

    @Test
    void deveExporSwaggerComSessaoCsrfESemCampoUsuarioIdNosRequests() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        var spec = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.sessao.name").value("JSESSIONID"))
                .andExpect(jsonPath("$.components.schemas.ErroApiResponse").exists())
                .andExpect(jsonPath("$.paths['/api/rotas'].get.responses['401'].content['application/json'].schema['$ref']").value("#/components/schemas/ErroApiResponse"))
                .andExpect(jsonPath("$.paths['/api/auth/entrar']").exists())
                .andExpect(jsonPath("$.components.schemas.OtimizacaoRotaRequest.properties.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/rotas'].get.security[0].sessao").exists())
                .andReturn().getResponse().getContentAsString();
        assertThat(spec).doesNotContain("\"UsuarioAutenticado\"");
        mockMvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.withCredentials").value(true));
        mockMvc.perform(get("/swagger-ui/swagger-initializer.js")).andExpect(status().isOk())
                .andExpect(content().string(containsString("XSRF-TOKEN")))
                .andExpect(content().string(containsString("X-XSRF-TOKEN")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"curta", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
            "áááááááááááááááááááááááááááááááááááááááá"})
    void deveValidarComprimentoDaSenhaInclusiveBytesUtf8(String senha) throws Exception {
        var cliente = csrf(null);
        enviar(cliente, post("/api/auth/cadastrar").contentType(MediaType.APPLICATION_JSON)
                .content(cadastroJson(UUID.randomUUID() + "@example.com", senha))).andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString(senha))));
    }

    @Test
    void deveValidarPaginacaoEPadronizarErrosComIdentificadorSemDadosInternos() throws Exception {
        var cliente = entrar(cadastrar());
        var resposta = enviar(cliente, get("/api/rotas").param("pagina", "-1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.requisicaoId").isString()).andExpect(jsonPath("$.status").value(400)).andReturn().getResponse();
        String id = JsonPath.read(resposta.getContentAsString(), "$.requisicaoId");
        assertThat(resposta.getHeader("X-Request-Id")).isEqualTo(id);
        enviar(cliente, get("/api/rotas").param("tamanho", "101")).andExpect(status().isBadRequest());
        enviar(cliente, post("/api/rotas/{id}/otimizar", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitudeOrigem\":91,\"longitudeOrigem\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos[0].campo").value("latitudeOrigem"));
        assertThat(resposta.getContentAsString()).doesNotContain("Exception", "SQL", "senha", "rejectedValue");
    }

    @Test
    void deveBloquearApiAnonimaEBasicAuthEUsuarioIdNaQuery() throws Exception {
        mockMvc.perform(get("/api/rotas").param("usuarioId", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mockMvc.perform(get("/api/rotas").header("Authorization", "Basic dGVzdGU6dGVzdGU="))
                .andExpect(status().isUnauthorized());
    }

    private String cadastrar() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        var resposta = enviar(csrf(null), post("/api/auth/cadastrar").contentType(MediaType.APPLICATION_JSON)
                .content(cadastroJson(email, SENHA))).andExpect(status().isCreated()).andReturn().getResponse();
        usuariosCriados.add(UUID.fromString(JsonPath.read(resposta.getContentAsString(), "$.id")));
        return email;
    }

    private Cliente entrar(String email) throws Exception {
        var resultado = enviar(csrf(null), post("/api/auth/entrar").contentType(MediaType.APPLICATION_JSON)
                .content(loginJson(email, SENHA))).andExpect(status().isOk()).andReturn();
        return csrf((MockHttpSession) resultado.getRequest().getSession(false));
    }

    private Cliente csrf(MockHttpSession sessao) throws Exception {
        var request = get("/api/auth/csrf");
        if (sessao != null) request.session(sessao);
        var resultado = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        CsrfResponse token = mapper.readValue(resultado.getResponse().getContentAsString(), CsrfResponse.class);
        Cookie cookie = resultado.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getValue()).isEqualTo(token.token());
        return new Cliente(sessao, cookie, token.headerName(), token.token());
    }

    private ResultActions enviar(Cliente cliente, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        request.cookie(cliente.cookie()).header(cliente.header(), cliente.token());
        if (cliente.sessao() != null) request.session(cliente.sessao());
        return mockMvc.perform(request);
    }

    private UUID importar(Cliente cliente, UUID proprietarioForjado) throws Exception {
        var arquivo = new MockMultipartFile("arquivo", "rota.csv", "text/csv", CSV.getBytes(StandardCharsets.UTF_8));
        var request = multipart("/api/rotas/importar").file(arquivo);
        if (proprietarioForjado != null) request.param("usuarioId", proprietarioForjado.toString());
        var resposta = enviar(cliente, request).andExpect(status().isCreated()).andReturn().getResponse();
        return UUID.fromString(JsonPath.read(resposta.getContentAsString(), "$.rotaId"));
    }

    private String cadastroJson(String email, String senha) throws Exception {
        return mapper.writeValueAsString(java.util.Map.of("nome", " Entregador ", "email", email, "senha", senha));
    }

    private String loginJson(String email, String senha) throws Exception {
        return mapper.writeValueAsString(java.util.Map.of("email", email, "senha", senha));
    }

    private record Cliente(MockHttpSession sessao, Cookie cookie, String header, String token) {
    }
}
