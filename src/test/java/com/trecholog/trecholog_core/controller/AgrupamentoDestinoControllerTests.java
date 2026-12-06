package com.trecholog.trecholog_core.controller;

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
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.trecholog.trecholog_core.support.EncomendaFixture.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AgrupamentoDestinoControllerTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RotaRepository rotaRepository;
    @Autowired
    private EncomendaRepository encomendaRepository;
    @Autowired
    private DestinoFisicoRepository destinoFisicoRepository;
    @Autowired
    private AgrupamentoDestinoService agrupamentoDestinoService;
    @Autowired
    private EntityManager entityManager;

    private Rota rota;

    @BeforeEach
    void prepararRota() {
        Usuario usuario = new Usuario();
        usuario.setNome("Entregador de teste");
        usuario.setEmail(UUID.randomUUID() + "@example.com");
        usuario.setSenha("hash-apenas-para-teste");
        usuarioRepository.saveAndFlush(usuario);
        rota = new Rota();
        rota.setUsuarioId(usuario.getId());
        rota.setNome("Rota de teste");
        rota.setIdentificadorOriginal("AT-FASE4");
        rotaRepository.saveAndFlush(rota);
    }

    @Test
    void deveAgruparPeloEnderecoEPreservarOriginaisNaPersistencia() throws Exception {
        var primeira = nova("BR001", "  R. São João, 120, Apto. 201  ");
        primeira.setSequenceOriginal("009");
        primeira.setStopOriginal("1");
        primeira.setLatitudeOriginal("-23.5500000");
        primeira.setLongitudeOriginal("-46.6300000");
        salvar(primeira);
        var segunda = nova("BR002", "Rua São João 120 Apartamento 201");
        segunda.setSequenceOriginal("2");
        segunda.setStopOriginal("8");
        salvar(segunda);

        mockMvc.perform(post("/api/rotas/{id}/agrupar", rota.getId()).contentType(MediaType.APPLICATION_JSON).content(corpo()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeDestinos").value(1))
                .andExpect(jsonPath("$.quantidadeEncomendas").value(2))
                .andExpect(jsonPath("$.quantidadeEncomendasSemDestino").value(0))
                .andExpect(jsonPath("$.destinos[0].quantidadeEncomendas").value(2))
                .andExpect(jsonPath("$.destinos[0].ordemOriginal").value(2));
        entityManager.clear();
        var persistida = encomendaRepository.findById(primeira.getId()).orElseThrow();
        assertThat(persistida.getEnderecoOriginal()).isEqualTo("  R. São João, 120, Apto. 201  ");
        assertThat(persistida.getSequenceOriginal()).isEqualTo("009");
        assertThat(persistida.getStopOriginal()).isEqualTo("1");
        assertThat(persistida.getLatitudeOriginal()).isEqualTo("-23.5500000");
        assertThat(persistida.getCepOriginal()).isEqualTo("01001-000");
        assertThat(persistida.getDestinoFisicoId()).isEqualTo(
                encomendaRepository.findById(segunda.getId()).orElseThrow().getDestinoFisicoId());
        var destino = destinoFisicoRepository.findById(persistida.getDestinoFisicoId()).orElseThrow();
        assertThat(destino.getOrdemOtimizada()).isNull();
        assertThat(destino.getLatitude()).isEqualTo(-23.55);
        assertThat(encomendaRepository.countByDestinoFisicoId(destino.getId())).isEqualTo(2);
    }

    @Test
    void deveManterImoveisComMesmoStopSeparados() {
        for (int numero : new int[] {1, 2, 127, 128}) {
            salvar(nova("BR" + numero, "Rua X, " + numero));
        }
        var resposta = agrupamentoDestinoService.agrupar(rota.getId(), rota.getUsuarioId());
        assertThat(resposta.quantidadeDestinos()).isEqualTo(4);
        assertThat(resposta.destinos()).allMatch(destino -> destino.quantidadeEncomendas() == 1);
    }

    @Test
    void devePreservarEncomendasSemNumeroOuEnderecoEmDestinosParaRevisao() {
        var primeira = nova("BR001", "Rua X, s/n");
        primeira.setSequenceOriginal("-");
        primeira.setStopOriginal("-");
        salvar(primeira);
        var segunda = nova("BR002", null);
        segunda.setLatitudeOriginal("-23.55");
        segunda.setLongitudeOriginal("-46.63");
        salvar(segunda);
        var resposta = agrupamentoDestinoService.agrupar(rota.getId(), rota.getUsuarioId());
        entityManager.clear();
        assertThat(resposta.quantidadeDestinos()).isEqualTo(2);
        assertThat(resposta.destinosParaRevisao()).isEqualTo(2);
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).allSatisfy(destino -> {
            assertThat(destino.isNecessitaRevisao()).isTrue();
            assertThat(destino.getMotivoRevisao()).isNotBlank();
        });
        assertThat(encomendaRepository.findAllByRotaId(rota.getId())).hasSize(2)
                .allSatisfy(encomenda -> assertThat(encomenda.getDestinoFisicoId()).isNotNull());
    }

    @Test
    void deveSerIdempotenteSemRecriarDestinosOuAlterarOrdens() {
        salvar(nova("BR001", "Rua X, 120"));
        salvar(nova("BR002", "R. X, 120"));
        var primeira = agrupamentoDestinoService.agrupar(rota.getId(), rota.getUsuarioId());
        var destino = destinoFisicoRepository.findById(primeira.destinos().getFirst().id()).orElseThrow();
        destino.setOrdemOtimizada(7);
        destinoFisicoRepository.flush();
        entityManager.clear();
        var segunda = agrupamentoDestinoService.agrupar(rota.getId(), rota.getUsuarioId());
        assertThat(segunda).isEqualTo(primeira);
        assertThat(destinoFisicoRepository.findById(destino.getId()).orElseThrow().getOrdemOtimizada()).isEqualTo(7);
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).hasSize(1);
    }

    @Test
    void deveConsultarAntesEDepoisDoAgrupamentoComContagemPelosVinculos() throws Exception {
        var primeira = salvar(nova("BR001", "Rua X, 120"));
        salvar(nova("BR002", "Rua X, 120"));
        mockMvc.perform(get("/api/rotas/{id}/destinos", rota.getId()).param("usuarioId", rota.getUsuarioId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeEncomendasSemDestino").value(2));
        agrupamentoDestinoService.agrupar(rota.getId(), rota.getUsuarioId());
        primeira.setDestinoFisicoId(null);
        encomendaRepository.flush();
        mockMvc.perform(get("/api/rotas/{id}/destinos", rota.getId()).param("usuarioId", rota.getUsuarioId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeEncomendas").value(2))
                .andExpect(jsonPath("$.quantidadeEncomendasSemDestino").value(1))
                .andExpect(jsonPath("$.destinos[0].quantidadeEncomendas").value(1));
    }

    @Test
    void deveRejeitarAgrupamentoEConsultaParaOutroUsuarioOuRotaInexistente() throws Exception {
        salvar(nova("BR001", "Rua X, 120"));
        String outroUsuario = "{\"usuarioId\":\"" + UUID.randomUUID() + "\"}";
        mockMvc.perform(post("/api/rotas/{id}/agrupar", rota.getId()).contentType(MediaType.APPLICATION_JSON).content(outroUsuario))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/rotas/{id}/destinos", rota.getId()).param("usuarioId", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/rotas/{id}/agrupar", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(corpo()))
                .andExpect(status().isNotFound());
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = StatusRota.class, names = {"EM_ANDAMENTO", "CONCLUIDA"})
    void deveImpedirAgrupamentoDeRotasEmExecucaoOuConcluidas(StatusRota statusRota) throws Exception {
        salvar(nova("BR001", "Rua X, 120"));
        rota.setStatus(statusRota);
        rotaRepository.flush();
        mockMvc.perform(post("/api/rotas/{id}/agrupar", rota.getId()).contentType(MediaType.APPLICATION_JSON).content(corpo()))
                .andExpect(status().isConflict());
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).isEmpty();
    }

    @Test
    void deveRejeitarRotaSemEncomendas() throws Exception {
        mockMvc.perform(post("/api/rotas/{id}/agrupar", rota.getId()).contentType(MediaType.APPLICATION_JSON).content(corpo()))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void deveRejeitarAgrupamentoParcialSemReescreverVinculosExistentes() throws Exception {
        DestinoFisico destino = new DestinoFisico();
        destino.setRotaId(rota.getId());
        destinoFisicoRepository.saveAndFlush(destino);
        var primeira = nova("BR001", "Rua X, 120");
        primeira.setDestinoFisicoId(destino.getId());
        salvar(primeira);
        salvar(nova("BR002", "Rua X, 120"));
        mockMvc.perform(post("/api/rotas/{id}/agrupar", rota.getId()).contentType(MediaType.APPLICATION_JSON).content(corpo()))
                .andExpect(status().isConflict());
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).hasSize(1);
        assertThat(encomendaRepository.findById(primeira.getId()).orElseThrow().getDestinoFisicoId()).isEqualTo(destino.getId());
    }

    @Test
    void naoDeveUsarStopComoOrdemOriginalQuandoSequenceEstiverAusente() {
        var encomenda = nova("BR001", "Rua X, 120");
        encomenda.setSequenceOriginal("-");
        encomenda.setStopOriginal("1");
        salvar(encomenda);
        assertThat(agrupamentoDestinoService.agrupar(rota.getId(), rota.getUsuarioId())
                .destinos().getFirst().ordemOriginal()).isNull();
    }

    @Test
    void deveRetornarErrosDeEntradaSemMensagemDeUpload() throws Exception {
        mockMvc.perform(post("/api/rotas/{id}/agrupar", rota.getId()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value(
                        "Informe UUIDs válidos para a rota e o usuário. O campo 'usuarioId' é obrigatório."));
        mockMvc.perform(post("/api/rotas/{id}/agrupar", "invalido").contentType(MediaType.APPLICATION_JSON).content(corpo()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/rotas/{id}/destinos", rota.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveManterRotasSeparadasMesmoComEnderecosIguais() {
        salvar(nova("BR001", "Rua X, 120"));
        Rota outra = new Rota();
        outra.setNome("Outra rota");
        outra.setUsuarioId(rota.getUsuarioId());
        rotaRepository.saveAndFlush(outra);
        var outraEncomenda = nova("BR002", "Rua X, 120");
        outraEncomenda.setRotaId(outra.getId());
        encomendaRepository.saveAndFlush(outraEncomenda);
        assertThat(agrupamentoDestinoService.agrupar(rota.getId(), rota.getUsuarioId()).quantidadeEncomendas()).isEqualTo(1);
        assertThat(outraEncomenda.getDestinoFisicoId()).isNull();
        assertThat(destinoFisicoRepository.findAllByRotaId(outra.getId())).isEmpty();
    }

    @Test
    void deveRetornarMensagemDeAgrupamentoParaFormatoHttpInvalido() throws Exception {
        mockMvc.perform(post("/api/rotas/{id}/agrupar", rota.getId())
                        .contentType(MediaType.TEXT_PLAIN).content(corpo()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.mensagem").value("Envie o agrupamento em JSON com o campo 'usuarioId'."));
    }

    private Encomenda salvar(Encomenda encomenda) {
        encomenda.setRotaId(rota.getId());
        return encomendaRepository.saveAndFlush(encomenda);
    }

    private String corpo() {
        return "{\"usuarioId\":\"" + rota.getUsuarioId() + "\"}";
    }
}
