package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.NominatimProperties;
import com.trecholog.trecholog_core.dto.geocoding.ConsultaGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import com.trecholog.trecholog_core.support.NominatimServidorFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static com.trecholog.trecholog_core.support.NominatimServidorFixture.RESPOSTA_VALIDA;
import static org.assertj.core.api.Assertions.assertThat;

class NominatimServiceTests {

    private NominatimServidorFixture servidor;
    private HttpClient httpClient;
    private final ConsultaGeocodificacao consulta = new ConsultaGeocodificacao("rua x", "120", "sao paulo", "sp", "01001000", "centro");

    @BeforeEach
    void iniciarServidor() {
        servidor = new NominatimServidorFixture();
        httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(500)).build();
    }

    @AfterEach
    void encerrarServidor() {
        servidor.close();
        httpClient.close();
    }

    @Test
    void deveConsultarSearchComParametrosIdentificacaoEValidarEndereco() {
        var resultado = service(Duration.ZERO, Duration.ofSeconds(2), true).consultar(consulta);
        assertThat(resultado.status()).isEqualTo(StatusGeocodificacao.GEOCODIFICADO);
        assertThat(resultado.coordenada().latitude()).isEqualTo(-23.55);
        assertThat(resultado.provedor()).isEqualTo(servidor.url().toString());
        assertThat(resultado.chave()).hasSize(64);
        var requisicao = servidor.requisicoes().getFirst();
        assertThat(requisicao.userAgent()).isEqualTo("Trecholog-Test/1.0");
        String query = java.net.URLDecoder.decode(requisicao.uri().getRawQuery(), java.nio.charset.StandardCharsets.UTF_8);
        assertThat(query).contains("street=120 rua x", "city=sao paulo", "state=sp", "postalcode=01001000",
                "format=jsonv2", "addressdetails=1", "countrycodes=br");
        assertThat(query).doesNotContain("q=", "apartamento");
    }

    @Test
    void deveTratarEnderecoNaoEncontrado() {
        servidor.responder(200, "[]");
        var resultado = service(Duration.ZERO, Duration.ofSeconds(2), true).consultar(consulta);
        assertThat(resultado.status()).isEqualTo(StatusGeocodificacao.NAO_ENCONTRADO);
        assertThat(resultado.coordenada()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{", "[]invalido", "{}", "<html>erro</html>"})
    void deveTratarRespostaMalformadaSemAproveitarCoordenadas(String corpo) {
        servidor.responder(200, corpo);
        var resultado = service(Duration.ZERO, Duration.ofSeconds(2), true).consultar(consulta);
        assertThat(resultado.status()).isEqualTo(StatusGeocodificacao.FALHA);
        assertThat(resultado.coordenada()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"91", "NaN", "Infinity", "abc"})
    void deveRecusarCoordenadasInvalidasDoProvedor(String latitude) {
        servidor.responder(200, RESPOSTA_VALIDA.replace("-23.5500000", latitude));
        assertThat(service(Duration.ZERO, Duration.ofSeconds(2), true).consultar(consulta).status())
                .isEqualTo(StatusGeocodificacao.FALHA);
    }

    @ParameterizedTest
    @ValueSource(strings = {"numero", "logradouro", "cidade", "estado", "cep", "bairro", "sem-bairro", "pais", "sem-numero"})
    void deveRecusarResultadoQueNaoConfirmaImovel(String campo) {
        String corpo = switch (campo) {
            case "numero" -> RESPOSTA_VALIDA.replace("\"house_number\":\"120\"", "\"house_number\":\"121\"");
            case "logradouro" -> RESPOSTA_VALIDA.replace("\"road\":\"Rua X\"", "\"road\":\"Rua Y\"");
            case "cidade" -> RESPOSTA_VALIDA.replace("\"city\":\"São Paulo\"", "\"city\":\"Outra cidade\"");
            case "estado" -> RESPOSTA_VALIDA.replace("\"state\":\"São Paulo\"", "\"state\":\"Rio de Janeiro\"");
            case "cep" -> RESPOSTA_VALIDA.replace("01001-000", "99999-999");
            case "bairro" -> RESPOSTA_VALIDA.replace("\"suburb\":\"Centro\"", "\"suburb\":\"Outro bairro\"");
            case "sem-bairro" -> RESPOSTA_VALIDA.replace("\"suburb\":\"Centro\",", "");
            case "pais" -> RESPOSTA_VALIDA.replace("\"country_code\":\"br\"", "\"country_code\":\"pt\"");
            default -> RESPOSTA_VALIDA.replace("\"house_number\":\"120\",", "");
        };
        servidor.responder(200, corpo);
        var resultado = service(Duration.ZERO, Duration.ofSeconds(2), true).consultar(consulta);
        assertThat(resultado.status()).isEqualTo(StatusGeocodificacao.REVISAO_NECESSARIA);
        assertThat(resultado.coordenada()).isNull();
    }

    @Test
    void deveRecusarMultiplosPontosCompativeisSemEscolherPrimeiro() {
        String item = RESPOSTA_VALIDA.strip().substring(1, RESPOSTA_VALIDA.strip().length() - 1);
        servidor.responder(200, "[" + item + "," + item.replace("-23.5500000", "-23.5600000") + "]");
        assertThat(service(Duration.ZERO, Duration.ofSeconds(2), true).consultar(consulta).status())
                .isEqualTo(StatusGeocodificacao.REVISAO_NECESSARIA);
    }

    @ParameterizedTest
    @ValueSource(ints = {403, 429, 500, 503})
    void deveTratarFalhasHttp(int status) {
        servidor.responder(status, "{\"error\":\"erro simulado\"}");
        assertThat(service(Duration.ZERO, Duration.ofSeconds(2), true).consultar(consulta).status())
                .isEqualTo(StatusGeocodificacao.FALHA);
    }

    @Test
    void deveRespeitarRetryAfterSemRepetirConsulta() {
        servidor.responder(429, "{}");
        servidor.retryAfter("120");
        var service = service(Duration.ZERO, Duration.ofSeconds(2), true);
        service.consultar(consulta);
        service.consultar(consulta);
        assertThat(servidor.requisicoes()).hasSize(1);
    }

    @Test
    void deveTratarTimeoutRealDoClienteHttp() {
        servidor.atrasar(300);
        var resultado = service(Duration.ZERO, Duration.ofMillis(80), true).consultar(consulta);
        assertThat(resultado.status()).isEqualTo(StatusGeocodificacao.FALHA);
        assertThat(resultado.erro()).contains("timeout");
    }

    @Test
    void deveRespeitarIntervaloEntreRequisicoes() {
        var service = service(Duration.ofMillis(100), Duration.ofSeconds(2), true);
        service.consultar(consulta);
        service.consultar(consulta);
        var requisicoes = servidor.requisicoes();
        assertThat(requisicoes).hasSize(2);
        assertThat(TimeUnit.NANOSECONDS.toMillis(requisicoes.get(1).inicioNanos() - requisicoes.get(0).inicioNanos()))
                .isGreaterThanOrEqualTo(70);
    }

    @Test
    void naoDeveConsultarQuandoIntegracaoEstiverDesabilitada() {
        assertThat(service(Duration.ZERO, Duration.ofSeconds(2), false).consultar(consulta).status())
                .isEqualTo(StatusGeocodificacao.FALHA);
        assertThat(servidor.requisicoes()).isEmpty();
    }

    @Test
    void deveTratarConexaoRecusada() throws java.io.IOException {
        URI url;
        try (var socket = new java.net.ServerSocket(0, 0, java.net.InetAddress.getByName("127.0.0.1"))) {
            url = URI.create("http://127.0.0.1:" + socket.getLocalPort());
        }
        var properties = new NominatimProperties(true, url, "Trecholog-Test/1.0",
                Duration.ofMillis(500), Duration.ofSeconds(1), Duration.ZERO,
                Duration.ofHours(1), Duration.ofMinutes(1));
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(1));
        var service = new NominatimService(RestClient.builder().requestFactory(factory).build(),
                properties, new NormalizacaoEnderecoService());
        assertThat(service.consultar(consulta).status()).isEqualTo(StatusGeocodificacao.FALHA);
    }

    private NominatimService service(Duration intervalo, Duration timeout, boolean habilitado) {
        var properties = new NominatimProperties(habilitado, servidor.url(), "Trecholog-Test/1.0",
                Duration.ofMillis(500), timeout, intervalo, Duration.ofHours(1), Duration.ofMinutes(1));
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(timeout);
        return new NominatimService(RestClient.builder().requestFactory(factory).build(), properties,
                new NormalizacaoEnderecoService());
    }
}
