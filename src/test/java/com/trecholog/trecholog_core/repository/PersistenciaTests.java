package com.trecholog.trecholog_core.repository;

import com.trecholog.trecholog_core.enums.StatusDestinoFisico;
import com.trecholog.trecholog_core.enums.StatusRota;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import com.trecholog.trecholog_core.model.Usuario;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class PersistenciaTests {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RotaRepository rotaRepository;

    @Autowired
    private EncomendaRepository encomendaRepository;

    @Autowired
    private DestinoFisicoRepository destinoFisicoRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void devePersistirUsuarioERotaComUuidDatasEStatusInicial() {
        Usuario usuario = salvarUsuario("entregador@example.com");
        Rota rota = salvarRota(usuario);
        UUID usuarioId = usuario.getId();
        UUID rotaId = rota.getId();
        entityManager.clear();

        Usuario usuarioPersistido = usuarioRepository.findById(usuarioId).orElseThrow();
        Rota rotaPersistida = rotaRepository.findById(rotaId).orElseThrow();

        assertThat(usuarioPersistido.getDataCadastro()).isNotNull();
        assertThat(usuarioPersistido.getSenha()).isEqualTo(usuario.getSenha());
        assertThat(usuarioRepository.findByEmailIgnoreCase("ENTREGADOR@example.com"))
                .isPresent();
        assertThat(rotaPersistida.getUsuarioId()).isEqualTo(usuarioId);
        assertThat(rotaPersistida.getDataCriacao()).isNotNull();
        assertThat(rotaPersistida.getStatus()).isEqualTo(StatusRota.PENDENTE);
        assertThat(rotaPersistida.getLatitudeOrigem()).isNull();
        assertThat(rotaPersistida.getDataInicio()).isNull();
        assertThat(rotaPersistida.getDataConclusao()).isNull();
        assertThat(rotaRepository.findAllByUsuarioId(usuarioId))
                .extracting(Rota::getId).containsExactly(rotaId);
    }

    @Test
    void devePreservarDadosOriginaisSemDestinoEComInformacoesAusentes() {
        Rota rota = salvarRota(salvarUsuario("entregador@example.com"));
        Encomenda encomenda = novaEncomenda(rota, "000123BR");
        encomenda.setSequenceOriginal("-");
        encomenda.setStopOriginal(null);
        encomenda.setEnderecoOriginal("  Rua São José, 00120, Apartamento 201  ");
        encomenda.setBairroOriginal("Centro");
        encomenda.setCidadeOriginal("São Paulo");
        encomenda.setEstadoOriginal("SP");
        encomenda.setCepOriginal("01001-000");
        encomenda.setLatitudeOriginal("-23.5500000");
        encomenda.setLongitudeOriginal("-");
        UUID id = encomendaRepository.saveAndFlush(encomenda).getId();
        entityManager.clear();

        Encomenda persistida = encomendaRepository.findById(id).orElseThrow();
        assertThat(persistida.getIdentificadorOriginal()).isEqualTo("AT-0001");
        assertThat(persistida.getCodigoRastreamento()).isEqualTo("000123BR");
        assertThat(persistida.getSequenceOriginal()).isEqualTo("-");
        assertThat(persistida.getStopOriginal()).isNull();
        assertThat(persistida.getEnderecoOriginal())
                .isEqualTo("  Rua São José, 00120, Apartamento 201  ");
        assertThat(persistida.getBairroOriginal()).isEqualTo("Centro");
        assertThat(persistida.getCidadeOriginal()).isEqualTo("São Paulo");
        assertThat(persistida.getEstadoOriginal()).isEqualTo("SP");
        assertThat(persistida.getCepOriginal()).isEqualTo("01001-000");
        assertThat(persistida.getLatitudeOriginal()).isEqualTo("-23.5500000");
        assertThat(persistida.getLongitudeOriginal()).isEqualTo("-");
        assertThat(persistida.getDestinoFisicoId()).isNull();
        assertThat(persistida.getDataImportacao()).isNotNull();
    }

    @Test
    void deveVincularEncomendasSemSobrescreverOriginaisECalcularContagemAtual() {
        Rota rota = salvarRota(salvarUsuario("entregador@example.com"));
        DestinoFisico destino = salvarDestino(rota);
        Encomenda primeira = novaEncomenda(rota, "BR001");
        primeira.setSequenceOriginal("001");
        primeira.setStopOriginal("8");
        primeira.setEnderecoOriginal("Rua São José, 120, Apto 201");
        primeira.setLatitudeOriginal("-23.5500000");
        primeira.setDestinoFisicoId(destino.getId());
        encomendaRepository.saveAndFlush(primeira);

        Encomenda segunda = novaEncomenda(rota, "BR002");
        segunda.setSequenceOriginal("-");
        segunda.setStopOriginal("15");
        segunda.setDestinoFisicoId(destino.getId());
        encomendaRepository.saveAndFlush(segunda);

        primeira.setEnderecoOriginal("Alteracao que nao deve sobrescrever o original");
        primeira.setSequenceOriginal("99");
        primeira.setStopOriginal("99");
        primeira.setLatitudeOriginal("0");
        destino.setEnderecoNormalizado("rua sao jose 120 apartamento 201");
        destino.setLatitude(-23.55);
        destino.setLongitude(-46.63);
        destino.setOrdemOriginal(1);
        destino.setOrdemOtimizada(2);
        destino.setTempoEstimadoSegundos(120.5);
        destinoFisicoRepository.flush();
        entityManager.clear();

        Encomenda persistida = encomendaRepository.findById(primeira.getId()).orElseThrow();
        DestinoFisico destinoPersistido = destinoFisicoRepository.findById(destino.getId()).orElseThrow();
        assertThat(persistida.getEnderecoOriginal()).isEqualTo("Rua São José, 120, Apto 201");
        assertThat(persistida.getSequenceOriginal()).isEqualTo("001");
        assertThat(persistida.getStopOriginal()).isEqualTo("8");
        assertThat(persistida.getLatitudeOriginal()).isEqualTo("-23.5500000");
        assertThat(destinoPersistido.getLatitude()).isEqualTo(-23.55);
        assertThat(destinoPersistido.getOrdemOriginal()).isEqualTo(1);
        assertThat(destinoPersistido.getOrdemOtimizada()).isEqualTo(2);
        assertThat(destinoPersistido.getTempoEstimadoSegundos()).isEqualTo(120.5);
        assertThat(destinoPersistido.getStatus()).isEqualTo(StatusDestinoFisico.PENDENTE);
        assertThat(destinoPersistido.getComplemento()).isEqualTo("Apartamento 201");
        assertThat(encomendaRepository.countByDestinoFisicoId(destino.getId())).isEqualTo(2);
        assertThat(encomendaRepository.findAllByRotaId(rota.getId())).hasSize(2);
        assertThat(destinoFisicoRepository.findAllByRotaId(rota.getId())).hasSize(1);

        Encomenda segundaPersistida = encomendaRepository.findById(segunda.getId()).orElseThrow();
        segundaPersistida.setDestinoFisicoId(null);
        encomendaRepository.flush();
        assertThat(encomendaRepository.countByDestinoFisicoId(destino.getId())).isEqualTo(1);
        assertThat(encomendaRepository.findAllByRotaId(rota.getId())).hasSize(2);
    }

    @Test
    void deveRejeitarEmailDuplicadoIndependentementeDeMaiusculas() {
        salvarUsuario("entregador@example.com");
        assertThatThrownBy(() -> salvarUsuario("ENTREGADOR@example.com"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deveRejeitarRotaSemUsuarioExistente() {
        Rota rota = new Rota();
        rota.setUsuarioId(UUID.randomUUID());
        rota.setNome("Rota de teste");
        assertThatThrownBy(() -> rotaRepository.saveAndFlush(rota))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deveRejeitarEncomendaAssociadaADestinoDeOutraRota() {
        Usuario usuario = salvarUsuario("entregador@example.com");
        Rota primeira = salvarRota(usuario);
        Rota segunda = salvarRota(usuario);
        DestinoFisico destino = salvarDestino(segunda);
        Encomenda encomenda = novaEncomenda(primeira, "BR001");
        encomenda.setDestinoFisicoId(destino.getId());

        assertThatThrownBy(() -> encomendaRepository.saveAndFlush(encomenda))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deveImpedirExclusaoDeDestinoComEncomendasVinculadas() {
        Rota rota = salvarRota(salvarUsuario("entregador@example.com"));
        DestinoFisico destino = salvarDestino(rota);
        Encomenda encomenda = novaEncomenda(rota, "BR001");
        encomenda.setDestinoFisicoId(destino.getId());
        encomendaRepository.saveAndFlush(encomenda);

        assertThatThrownBy(() -> {
            destinoFisicoRepository.deleteById(destino.getId());
            destinoFisicoRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-90.1, 90.1, Double.NaN, Double.POSITIVE_INFINITY})
    void deveRejeitarLatitudeTratadaInvalida(double latitude) {
        Rota rota = salvarRota(salvarUsuario("entregador@example.com"));
        DestinoFisico destino = new DestinoFisico();
        destino.setRotaId(rota.getId());
        destino.setLatitude(latitude);
        destino.setLongitude(-46.63);

        assertThatThrownBy(() -> destinoFisicoRepository.saveAndFlush(destino))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deveRejeitarOrigemComCoordenadaAusente() {
        Rota rota = salvarRota(salvarUsuario("entregador@example.com"));
        rota.setLatitudeOrigem(-23.55);

        assertThatThrownBy(rotaRepository::flush)
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void deveExigirMotivoParaDestinoNaoRealizado(String motivo) {
        Rota rota = salvarRota(salvarUsuario("entregador@example.com"));
        DestinoFisico destino = new DestinoFisico();
        destino.setRotaId(rota.getId());
        destino.setStatus(StatusDestinoFisico.NAO_REALIZADA);
        destino.setMotivoNaoRealizacao(motivo);

        assertThatThrownBy(() -> destinoFisicoRepository.saveAndFlush(destino))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void devePersistirDestinoNaoRealizadoComMotivo() {
        Rota rota = salvarRota(salvarUsuario("entregador@example.com"));
        DestinoFisico destino = salvarDestino(rota);
        destino.setStatus(StatusDestinoFisico.NAO_REALIZADA);
        destino.setMotivoNaoRealizacao("Destinatario ausente");
        destinoFisicoRepository.flush();
        entityManager.clear();

        DestinoFisico persistido = destinoFisicoRepository.findById(destino.getId()).orElseThrow();
        assertThat(persistido.getStatus()).isEqualTo(StatusDestinoFisico.NAO_REALIZADA);
        assertThat(persistido.getMotivoNaoRealizacao()).isEqualTo("Destinatario ausente");
    }

    private Usuario salvarUsuario(String email) {
        Usuario usuario = new Usuario();
        usuario.setNome("Entregador de teste");
        usuario.setEmail(email);
        usuario.setSenha("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy");
        return usuarioRepository.saveAndFlush(usuario);
    }

    private Rota salvarRota(Usuario usuario) {
        Rota rota = new Rota();
        rota.setUsuarioId(usuario.getId());
        rota.setNome("Rota de teste");
        rota.setIdentificadorOriginal("AT-0001");
        return rotaRepository.saveAndFlush(rota);
    }

    private DestinoFisico salvarDestino(Rota rota) {
        DestinoFisico destino = new DestinoFisico();
        destino.setRotaId(rota.getId());
        destino.setLogradouro("Rua São José");
        destino.setNumero("120");
        destino.setComplemento("Apartamento 201");
        return destinoFisicoRepository.saveAndFlush(destino);
    }

    private Encomenda novaEncomenda(Rota rota, String codigo) {
        Encomenda encomenda = new Encomenda();
        encomenda.setRotaId(rota.getId());
        encomenda.setIdentificadorOriginal(rota.getIdentificadorOriginal());
        encomenda.setCodigoRastreamento(codigo);
        return encomenda;
    }
}
