package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.OsrmProperties;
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
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class OsrmTableServiceTests {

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
    void deveEnviarLongitudeAntesDaLatitudeERequisitarTempoEDistancia() {
        var matriz = service(100, true, Duration.ofSeconds(2)).consultar(List.of(
                new CoordenadaGeografica(-23.5, -46.5), new CoordenadaGeografica(-23.6, -46.6)));
        var requisicao = servidor.requisicoes().getFirst();

        assertThat(requisicao.uri().getPath()).isEqualTo("/table/v1/driving/-46.5,-23.5;-46.6,-23.6");
        assertThat(requisicao.uri().getQuery()).contains("annotations=duration,distance", "sources=0;1", "destinations=0;1")
                .doesNotContain("fallback_speed");
        assertThat(requisicao.userAgent()).isEqualTo("Trecholog-Test/1.0");
        assertThat(matriz.tempo(0, 1)).isCloseTo(100, within(0.000001));
    }

    @Test
    void deveReconstruirMatrizAcimaDoLimiteComIndicesCorretosNosBlocos() {
        var pontos = IntStream.range(0, 7).mapToObj(i -> new CoordenadaGeografica(-20, -40 + i * 0.01)).toList();
        var matriz = service(4, true, Duration.ofSeconds(2)).consultar(pontos);

        assertThat(servidor.requisicoes()).hasSize(16);
        servidor.requisicoes().forEach(requisicao -> {
            String path = requisicao.uri().getPath();
            assertThat(path.substring(path.lastIndexOf('/') + 1).split(";").length).isLessThanOrEqualTo(4);
        });
        for (int i = 0; i < pontos.size(); i++) {
            for (int j = 0; j < pontos.size(); j++) {
                assertThat(matriz.tempo(i, j)).isCloseTo(Math.abs(i - j) * 10.0, within(0.000001));
                assertThat(matriz.distancia(i, j)).isCloseTo(Math.abs(i - j) * 10.0, within(0.000001));
            }
        }
    }

    @Test
    void deveAtenderRotaCom114DestinosSemExceder100CoordenadasPorConsulta() {
        var pontos = IntStream.range(0, 115).mapToObj(i -> new CoordenadaGeografica(-20, -40 + i * 0.001)).toList();
        var matriz = service(100, true, Duration.ofSeconds(2)).consultar(pontos);

        assertThat(servidor.requisicoes()).hasSize(9);
        assertThat(matriz.tamanho()).isEqualTo(115);
        assertThat(matriz.tempo(0, 114)).isCloseTo(114, within(0.000001));
        assertThat(matriz.tempo(114, 0)).isCloseTo(114, within(0.000001));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{", "{}", "[]", "{\"code\":\"NoTable\"}",
            "{\"code\":\"Ok\",\"durations\":[[0,1]],\"distances\":[[0,1]]}",
            "{\"code\":\"Ok\",\"durations\":[[0,-1],[1,0]],\"distances\":[[0,1],[1,0]]}",
            "{\"code\":\"Ok\",\"durations\":[[0,\"NaN\"],[1,0]],\"distances\":[[0,1],[1,0]]}",
            "{\"code\":\"Ok\",\"durations\":[[0,1],[1,0]],\"distances\":[[0,1],[1,0]],\"fallback_speed_cells\":[[0,1]]}"})
    void deveRejeitarRespostasInvalidasSemFallbackEmLinhaReta(String corpo) {
        servidor.responder(200, corpo);
        assertThatThrownBy(() -> service(100, true, Duration.ofSeconds(2)).consultar(pontos()))
                .isInstanceOf(OtimizacaoException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void deveSinalizarPontosSemConexaoQuandoUmaCelulaForNula() {
        servidor.responder(200, "{\"code\":\"Ok\",\"durations\":[[0,null],[1,0]],\"distances\":[[0,1],[1,0]]}");
        assertThatThrownBy(() -> service(100, true, Duration.ofSeconds(2)).consultar(pontos()))
                .isInstanceOf(OtimizacaoException.class)
                .extracting("status").isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void deveTratarErroHttp() {
        servidor.responder(503, "<html>indisponivel</html>");
        assertThatThrownBy(() -> service(100, true, Duration.ofSeconds(2)).consultar(pontos()))
                .isInstanceOf(OtimizacaoException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void deveTratarTimeoutSemAguardarIndefinidamente() {
        servidor.atraso(300);
        assertThatThrownBy(() -> service(100, true, Duration.ofMillis(30)).consultar(pontos()))
                .isInstanceOf(OtimizacaoException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void deveRespeitarBloqueioDoProvedorSemRepetirConsultaImediatamente() {
        servidor.responder(429, "{}");
        servidor.retryAfter("60");
        var service = service(100, true, Duration.ofSeconds(2));

        assertThatThrownBy(() -> service.consultar(pontos())).isInstanceOf(OtimizacaoException.class);
        assertThatThrownBy(() -> service.consultar(pontos())).isInstanceOf(OtimizacaoException.class);
        assertThat(servidor.requisicoes()).hasSize(1);
    }

    @Test
    void naoDeveChamarServidorQuandoDesabilitado() {
        assertThatThrownBy(() -> service(100, false, Duration.ofSeconds(2)).consultar(pontos()))
                .isInstanceOf(OtimizacaoException.class)
                .extracting("status").isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(servidor.requisicoes()).isEmpty();
    }

    private List<CoordenadaGeografica> pontos() {
        return List.of(new CoordenadaGeografica(0, 0), new CoordenadaGeografica(0, 1));
    }

    private OsrmTableService service(int limite, boolean habilitado, Duration timeout) {
        var properties = new OsrmProperties(habilitado, servidor.url(), "Trecholog-Test/1.0", "driving",
                Duration.ofMillis(500), timeout, Duration.ZERO, limite, 300, 100);
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(timeout);
        return new OsrmTableService(new OsrmClient(RestClient.builder().requestFactory(factory).build(), properties), properties);
    }
}
