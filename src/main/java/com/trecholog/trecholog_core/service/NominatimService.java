package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.NominatimProperties;
import com.trecholog.trecholog_core.dto.geocoding.ConsultaGeocodificacao;
import com.trecholog.trecholog_core.dto.geocoding.NominatimResponse;
import com.trecholog.trecholog_core.dto.geocoding.ResultadoGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.util.ChaveGeocodificacaoUtil;
import com.trecholog.trecholog_core.util.CoordenadasUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Map;

@Service
public class NominatimService {

    private static final Logger log = LoggerFactory.getLogger(NominatimService.class);
    private final RestClient client;
    private final NominatimProperties properties;
    private final NormalizacaoEnderecoService normalizacaoEnderecoService;
    private long proximaRequisicaoNanos;
    private Instant bloqueadoAte = Instant.MIN;

    public NominatimService(@Qualifier("nominatimRestClient") RestClient client, NominatimProperties properties, NormalizacaoEnderecoService normalizacaoEnderecoService) {
        this.client = client;
        this.properties = properties;
        this.normalizacaoEnderecoService = normalizacaoEnderecoService;
    }

    public synchronized ResultadoGeocodificacao consultar(ConsultaGeocodificacao consulta) {
        if (!properties.habilitado()) {
            return resultado(StatusGeocodificacao.FALHA, null, "Integração Nominatim desabilitada. Configure a instância e a identificação da aplicação.", null);
        }

        if (Instant.now().isBefore(bloqueadoAte)) {
            return resultado(StatusGeocodificacao.FALHA, null, "Nominatim temporariamente bloqueado por limite ou permissão. Tente mais tarde.", consulta);
        }

        try {
            long espera = proximaRequisicaoNanos - System.nanoTime();
            if (proximaRequisicaoNanos != 0 && espera > 0) {
                Thread.sleep(Duration.ofNanos(espera));
            }
            proximaRequisicaoNanos = System.nanoTime() + properties.intervaloRequisicoes().toNanos();
            var uri = UriComponentsBuilder.fromUri(properties.urlBase()).pathSegment("search")
                    .queryParam("format", "jsonv2").queryParam("addressdetails", "1")
                    .queryParam("countrycodes", "br").queryParam("limit", "5").queryParam("dedupe", "0")
                    .queryParam("street", consulta.numero() + " " + consulta.logradouro())
                    .queryParam("city", consulta.cidade());
            if (!consulta.estado().isBlank()) {
                uri.queryParam("state", consulta.estado());
            }
            if (!consulta.cep().isBlank()) {
                uri.queryParam("postalcode", consulta.cep());
            }
            NominatimResponse[] resultados = client.get().uri(uri.build().encode().toUri())
                    .header(HttpHeaders.USER_AGENT, properties.userAgent())
                    .accept(MediaType.APPLICATION_JSON).retrieve().body(NominatimResponse[].class);
            return interpretar(consulta, resultados);
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 429 || status == 403) {
                bloqueadoAte = retryAfter(exception.getResponseHeaders());
            }
            log.warn("Nominatim respondeu HTTP {}.", status);
            return resultado(StatusGeocodificacao.FALHA, null,
                    "Nominatim respondeu HTTP " + status + "; a consulta precisa ser repetida posteriormente.", consulta);
        } catch (RestClientException | IllegalArgumentException exception) {
            log.warn("Falha de conexão, timeout ou resposta inválida do Nominatim: {}.", exception.getClass().getSimpleName());
            return resultado(StatusGeocodificacao.FALHA, null, "Falha de conexão, timeout ou resposta inválida do Nominatim.", consulta);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return resultado(StatusGeocodificacao.FALHA, null, "Consulta Nominatim interrompida.", consulta);
        }
    }

    private ResultadoGeocodificacao interpretar(ConsultaGeocodificacao consulta, NominatimResponse[] resultados) {
        if (resultados == null) {
            return resultado(StatusGeocodificacao.FALHA, null, "Nominatim retornou uma resposta vazia ou inválida.", consulta);
        }

        if (resultados.length == 0) {
            return resultado(StatusGeocodificacao.NAO_ENCONTRADO, null, "Endereço não encontrado no Nominatim.", consulta);
        }

        if (Arrays.stream(resultados).anyMatch(resultado -> resultado == null
                || CoordenadasUtil.interpretar(resultado.latitude(), resultado.longitude()).isEmpty())) {
            return resultado(StatusGeocodificacao.FALHA, null, "Nominatim retornou coordenadas inválidas.", consulta);
        }

        var correspondencias = Arrays.stream(resultados).filter(resultado -> corresponde(consulta, resultado.endereco()))
                .map(resultado -> CoordenadasUtil.interpretar(resultado.latitude(), resultado.longitude()).orElseThrow())
                .distinct().toList();

        if (correspondencias.size() != 1) {
            return resultado(StatusGeocodificacao.REVISAO_NECESSARIA, null,
                    "Nominatim não confirmou um único imóvel com número, logradouro e localização compatíveis.", consulta);
        }

        return resultado(StatusGeocodificacao.GEOCODIFICADO, correspondencias.getFirst(), null, consulta);
    }

    private boolean corresponde(ConsultaGeocodificacao consulta, Map<String, String> campos) {
        if (campos == null || !"br".equalsIgnoreCase(campos.get("country_code"))) {
            return false;
        }

        String logradouro = primeiro(campos, "road", "pedestrian", "residential", "footway");
        String numero = campos.get("house_number");

        if (logradouro.isBlank() || numero == null || numero.isBlank()) {
            return false;
        }

        Encomenda endereco = new Encomenda();
        endereco.setEnderecoOriginal(logradouro + ", " + numero);
        endereco.setCidadeOriginal(primeiro(campos, "city", "town", "village", "municipality"));
        String estado = primeiro(campos, "ISO3166-2-lvl4", "state");
        endereco.setEstadoOriginal(estado.startsWith("BR-") ? estado.substring(3) : estado);
        endereco.setCepOriginal(campos.get("postcode"));

        var normalizado = normalizacaoEnderecoService.normalizar(endereco);

        return consulta.logradouro().equals(normalizado.logradouro()) && consulta.numero().equals(normalizado.numero())
                && consulta.cidade().equals(normalizado.cidade())
                && (consulta.estado().isBlank() || consulta.estado().equals(normalizado.estado()))
                && (consulta.cep().isBlank() || consulta.cep().equals(normalizado.cep()))
                && bairroCompativel(consulta, campos);
    }

    private boolean bairroCompativel(ConsultaGeocodificacao consulta, Map<String, String> campos) {
        if (consulta.bairro().isBlank()) {
            return true;
        }
        return Arrays.stream(new String[] {"suburb", "neighbourhood", "city_district"})
                .map(campos::get).filter(valor -> valor != null && !valor.isBlank()).anyMatch(valor -> {
                    Encomenda endereco = new Encomenda();
                    endereco.setBairroOriginal(valor);
                    return consulta.bairro().equals(normalizacaoEnderecoService.normalizar(endereco).bairro());
                });
    }

    private String primeiro(Map<String, String> campos, String... nomes) {
        return Arrays.stream(nomes).map(campos::get).filter(valor -> valor != null && !valor.isBlank())
                .findFirst().orElse("");
    }

    private ResultadoGeocodificacao resultado(StatusGeocodificacao status, CoordenadaGeografica coordenada, String erro, ConsultaGeocodificacao consulta) {
        String provedor = consulta == null ? null : properties.provedor();
        return new ResultadoGeocodificacao(status, coordenada, erro, Instant.now(), provedor,
                provedor == null ? null : ChaveGeocodificacaoUtil.gerar(consulta, provedor));
    }

    private Instant retryAfter(HttpHeaders headers) {
        String valor = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);

        if (valor != null) {
            try {
                return Instant.now().plusSeconds(Math.max(1, Long.parseLong(valor)));
            } catch (NumberFormatException | ArithmeticException | java.time.DateTimeException exception) {
                try {
                    Instant data = ZonedDateTime.parse(valor, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                    return data.isAfter(Instant.now()) ? data : Instant.now().plusSeconds(60);
                } catch (DateTimeParseException ignored) {
                    return Instant.now().plusSeconds(60);
                }
            }
        }
        return Instant.now().plusSeconds(60);
    }
}
