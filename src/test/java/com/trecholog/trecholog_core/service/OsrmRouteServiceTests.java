package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.OsrmProperties;
import com.trecholog.trecholog_core.exception.OsrmException;
import com.trecholog.trecholog_core.exception.OtimizacaoException;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.support.OsrmServidorFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class OsrmRouteServiceTests {

    private static final String VALIDA = """
            {"code":"Ok","routes":[{"distance":10,"duration":20,
            "geometry":{"type":"LineString","coordinates":[[0,0],[1,1]]},"legs":[{"distance":10,"duration":20}]}]}
            """;

    private OsrmServidorFixture servidor;
    private HttpClient httpClient;

    @BeforeEach
    void iniciar() {
        servidor = new OsrmServidorFixture();
        httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(500)).build();
    }

    @AfterEach
    void encerrar() {
        servidor.close();
        httpClient.close();
    }

    @Test
    void devePreservarOrdemSolicitadaEGeometriaRecebidaSemSolicitarNavegacaoCurvaACurva() {
        var properties = properties(true, Duration.ZERO, Duration.ofSeconds(2));
        var service = new OsrmRouteService(client(properties), properties);
        var trajeto = service.consultar(List.of(new CoordenadaGeografica(0, 0),
                new CoordenadaGeografica(0, 2), new CoordenadaGeografica(0, 1)), "driving");

        assertThat(servidor.requisicoes()).hasSize(1);
        var requisicao = servidor.requisicoes().getFirst();
        assertThat(requisicao.uri().getPath()).endsWith("/route/v1/driving/0.0,0.0;2.0,0.0;1.0,0.0");
        assertThat(requisicao.uri().getQuery()).contains("steps=false", "overview=full", "geometries=geojson", "alternatives=false");
        assertThat(requisicao.userAgent()).isEqualTo("Trecholog-Test/1.0");
        assertThat(trajeto.geometria().type()).isEqualTo("MultiLineString");
        assertThat(trajeto.geometria().coordinates().getFirst()).hasSize(5);
        assertThat(trajeto.geometria().coordinates().getFirst().get(1).get(1)).isEqualTo(0.00005);
        assertThat(trajeto.distanciaMetros()).isEqualTo(3000);
    }

    @Test
    void deveDividirEmBlocosComUmPontoDeSobreposicaoSemAdicionarRetorno() {
        var properties = properties(true, Duration.ZERO, Duration.ofSeconds(2));
        var service = new OsrmRouteService(client(properties), properties);
        var pontos = IntStream.range(0, 7).mapToObj(i -> new CoordenadaGeografica(-20, -40 + i * 0.01)).toList();

        var trajeto = service.consultar(pontos, "driving");

        assertThat(servidor.requisicoes()).hasSize(2);
        assertThat(trajeto.geometria().coordinates()).hasSize(2);
        var linhas = trajeto.geometria().coordinates();
        assertThat(linhas.getFirst().getLast()).isEqualTo(linhas.getLast().getFirst());
        assertThat(trajeto.distanciaMetros()).isCloseTo(60, within(0.000001));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{", "{}", "[]", "{\"code\":\"Ok\",\"routes\":[]}", "{\"code\":\"InvalidQuery\"}"})
    void deveRejeitarRespostasIncompletasOuInvalidas(String corpo) {
        servidor.responder(200, corpo);
        assertFalha(HttpStatus.BAD_GATEWAY);
    }

    @ParameterizedTest
    @ValueSource(strings = {"custo-negativo", "nan", "latitude", "geometria", "trechos", "totais", "coordenadas"})
    void deveRejeitarGeometriaOuEstimativasInvalidas(String tipo) {
        String corpo = switch (tipo) {
            case "custo-negativo" -> VALIDA.replace("\"distance\":10", "\"distance\":-10");
            case "nan" -> VALIDA.replace("\"duration\":20", "\"duration\":\"NaN\"");
            case "latitude" -> VALIDA.replace("[1,1]", "[1,91]");
            case "geometria" -> VALIDA.replace("LineString", "Point");
            case "trechos" -> VALIDA.replace("\"legs\":[{\"distance\":10,\"duration\":20}]", "\"legs\":[]");
            case "totais" -> VALIDA.replaceFirst("\"distance\":10", "\"distance\":1000");
            default -> VALIDA.replace("[1,1]", "[null,1]");
        };
        servidor.responder(200, corpo);
        assertFalha(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void deveTratarAusenciaDeTrajeto() {
        servidor.responder(200, "{\"code\":\"NoRoute\"}");
        assertFalha(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void deveCompartilharBloqueioPorLimiteEntreRouteETable() {
        var properties = properties(true, Duration.ZERO, Duration.ofSeconds(2));
        var client = client(properties);
        servidor.responder(429, "{}");
        servidor.retryAfter("60");

        assertThatThrownBy(() -> new OsrmRouteService(client, properties).consultar(pontos(), "driving"))
                .isInstanceOf(OsrmException.class);
        assertThatThrownBy(() -> new OsrmTableService(client, properties).consultar(pontos()))
                .isInstanceOf(OtimizacaoException.class).extracting("status").isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(servidor.requisicoes()).hasSize(1);
    }

    @Test
    void deveCompartilharIntervaloEntreTableERoute() {
        var properties = properties(true, Duration.ofMillis(80), Duration.ofSeconds(2));
        var client = client(properties);
        new OsrmTableService(client, properties).consultar(pontos());
        new OsrmRouteService(client, properties).consultar(pontos(), "driving");

        var requisicoes = servidor.requisicoes();
        assertThat(requisicoes).hasSize(2);
        assertThat(requisicoes.get(1).instanteNanos() - requisicoes.getFirst().instanteNanos())
                .isGreaterThanOrEqualTo(TimeUnit.MILLISECONDS.toNanos(60));
    }

    @Test
    void deveTratarTimeout() {
        servidor.atraso(300);
        var properties = properties(true, Duration.ZERO, Duration.ofMillis(30));
        assertThatThrownBy(() -> new OsrmRouteService(client(properties), properties).consultar(pontos(), "driving"))
                .isInstanceOf(OsrmException.class).extracting("status").isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void naoDeveConsultarQuandoDesabilitadoOuPerfilForIncompativel() {
        var desabilitado = properties(false, Duration.ZERO, Duration.ofSeconds(2));
        assertThatThrownBy(() -> new OsrmRouteService(client(desabilitado), desabilitado).consultar(pontos(), "driving"))
                .isInstanceOf(OsrmException.class);
        var habilitado = properties(true, Duration.ZERO, Duration.ofSeconds(2));
        assertThatThrownBy(() -> new OsrmRouteService(client(habilitado), habilitado).consultar(pontos(), "cycling"))
                .isInstanceOf(OsrmException.class);
        assertThat(servidor.requisicoes()).isEmpty();
    }

    private void assertFalha(HttpStatus status) {
        var properties = properties(true, Duration.ZERO, Duration.ofSeconds(2));
        assertThatThrownBy(() -> new OsrmRouteService(client(properties), properties).consultar(pontos(), "driving"))
                .isInstanceOf(OsrmException.class).extracting("status").isEqualTo(status);
    }

    private List<CoordenadaGeografica> pontos() {
        return List.of(new CoordenadaGeografica(0, 0), new CoordenadaGeografica(0, 1));
    }

    private OsrmProperties properties(boolean habilitado, Duration intervalo, Duration timeout) {
        return new OsrmProperties(habilitado, servidor.url(), "Trecholog-Test/1.0", "driving",
                Duration.ofMillis(500), timeout, intervalo, 4, 300, 100);
    }

    private OsrmClient client(OsrmProperties properties) {
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.timeoutLeitura());
        return new OsrmClient(RestClient.builder().requestFactory(factory).build(), properties);
    }
}
