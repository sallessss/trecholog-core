package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.model.Usuario;
import com.trecholog.trecholog_core.repository.DestinoFisicoRepository;
import com.trecholog.trecholog_core.repository.EncomendaRepository;
import com.trecholog.trecholog_core.repository.RotaRepository;
import com.trecholog.trecholog_core.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.trecholog.trecholog_core.support.ArquivoRotaFixture.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ImportacaoRotaControllerTests {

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

    private UUID usuarioId;

    @BeforeEach
    void cadastrarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setNome("Entregador de teste");
        usuario.setEmail(UUID.randomUUID() + "@example.com");
        usuario.setSenha("hash-apenas-para-teste-de-importacao");
        usuarioId = usuarioRepository.saveAndFlush(usuario).getId();
    }

    @Test
    void deveImportarCsvPreservandoOriginaisSemAgruparOuOtimizar() throws Exception {
        var arquivo = csv(LINHA_VALIDA,
                LINHA_VALIDA.replace("BR001", "BR002").replace("AT001,1,8", "AT001,-,-"));
        mockMvc.perform(multipart("/api/rotas/importar").file(arquivo)
                        .param("usuarioId", usuarioId.toString()).param("nome", "Rota da manhã"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantidadeEncomendas").value(2))
                .andExpect(jsonPath("$.nome").value("Rota da manhã"))
                .andExpect(jsonPath("$.avisos.length()").value(2));

        var rotas = rotaRepository.findAllByUsuarioId(usuarioId);
        assertThat(rotas).hasSize(1);
        var rota = rotas.getFirst();
        assertThat(rota.getStatus()).isEqualTo(StatusRota.PENDENTE);
        assertThat(rota.getLatitudeOrigem()).isNull();
        assertThat(rota.getDuracaoEstimada()).isNull();
        var encomendas = encomendaRepository.findAllByRotaId(rota.getId());
        assertThat(encomendas).hasSize(2).allSatisfy(encomenda -> {
            assertThat(encomenda.getEnderecoOriginal()).isEqualTo("Rua São José, 120, Apartamento 201");
            assertThat(encomenda.getLatitudeOriginal()).isEqualTo("-23.5500000");
            assertThat(encomenda.getDestinoFisicoId()).isNull();
        });
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).isEmpty();
    }

    @Test
    void deveImportarXlsxComValoresNumericosTextuaisEVazios() throws Exception {
        mockMvc.perform(multipart("/api/rotas/importar").file(xlsx()).param("usuarioId", usuarioId.toString()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.quantidadeEncomendas").value(1));
        var rota = rotaRepository.findAllByUsuarioId(usuarioId).getFirst();
        var encomenda = encomendaRepository.findAllByRotaId(rota.getId()).getFirst();
        assertThat(encomenda.getCodigoRastreamento()).isEqualTo("000123BR");
        assertThat(encomenda.getCepOriginal()).isEqualTo("01001000");
        assertThat(encomenda.getLatitudeOriginal()).isEqualTo("-23.55000000001");
        assertThat(encomenda.getStopOriginal()).isEmpty();
        assertThat(encomenda.getEnderecoOriginal()).isEqualTo("  Rua São José, 120  ");
    }

    @Test
    void deveImportarCentoEQuatorzeEncomendasSemConsolidarEnderecos() throws Exception {
        String[] linhas = java.util.stream.IntStream.rangeClosed(1, 114)
                .mapToObj(numero -> LINHA_VALIDA.replace("BR001", "BR" + numero)).toArray(String[]::new);
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(linhas)).param("usuarioId", usuarioId.toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantidadeEncomendas").value(114));
        var rota = rotaRepository.findAllByUsuarioId(usuarioId).getFirst();
        assertThat(encomendaRepository.findAllByRotaId(rota.getId())).hasSize(114);
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).isEmpty();
    }

    @Test
    void deveRejeitarArquivoInteiroQuandoHouverCodigoDuplicado() throws Exception {
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA, LINHA_VALIDA))
                        .param("usuarioId", usuarioId.toString()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.erros[0].linha").value(3))
                .andExpect(jsonPath("$.erros[0].campo").value("SPX TN"));
        assertThat(rotaRepository.findAllByUsuarioId(usuarioId)).isEmpty();
    }

    @Test
    void deveRejeitarImportacaoRepetidaSemDuplicarEncomendas() throws Exception {
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA))
                        .param("usuarioId", usuarioId.toString()))
                .andExpect(status().isCreated());
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA.replace("AT001", " at001 ")))
                        .param("usuarioId", usuarioId.toString()))
                .andExpect(status().isConflict());
        var rotas = rotaRepository.findAllByUsuarioId(usuarioId);
        assertThat(rotas).hasSize(1);
        assertThat(encomendaRepository.findAllByRotaId(rotas.getFirst().getId())).hasSize(1);
    }

    @Test
    void devePermitirMesmoIdentificadorOriginalParaUsuariosDiferentes() throws Exception {
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA))
                        .param("usuarioId", usuarioId.toString())).andExpect(status().isCreated());
        cadastrarUsuario();
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA))
                        .param("usuarioId", usuarioId.toString())).andExpect(status().isCreated());
    }

    @Test
    void deveImportarCoordenadasInvalidasComAvisoSemPerderEncomenda() throws Exception {
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA.replace("-23.5500000", "NaN")))
                        .param("usuarioId", usuarioId.toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.avisos[0].campo").value("Latitude/Longitude"));
        var rota = rotaRepository.findAllByUsuarioId(usuarioId).getFirst();
        assertThat(encomendaRepository.findAllByRotaId(rota.getId()).getFirst().getLatitudeOriginal()).isEqualTo("NaN");
    }

    @Test
    void deveRejeitarUsuarioInexistenteSemCriarRota() throws Exception {
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA))
                        .param("usuarioId", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
        assertThat(rotaRepository.findAllByUsuarioId(usuarioId)).isEmpty();
    }

    @Test
    void deveRetornarErroCompreensivelParaParametrosAusentesOuInvalidos() throws Exception {
        mockMvc.perform(multipart("/api/rotas/importar").param("usuarioId", usuarioId.toString()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").exists());
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA)).param("usuarioId", "invalido"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").exists());
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveExigirMultipart() throws Exception {
        mockMvc.perform(post("/api/rotas/importar").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void deveRejeitarCabecalhoInvalidoENomeLongoSemPersistir() throws Exception {
        mockMvc.perform(multipart("/api/rotas/importar").file(texto("rota.csv", "AT ID,SPX TN\nAT001,BR001"))
                        .param("usuarioId", usuarioId.toString())).andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/api/rotas/importar").file(csv(LINHA_VALIDA))
                        .param("usuarioId", usuarioId.toString()).param("nome", "a".repeat(256)))
                .andExpect(status().isBadRequest());
        assertThat(rotaRepository.findAllByUsuarioId(usuarioId)).isEmpty();
    }
}
