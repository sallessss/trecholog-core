package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.OsrmProperties;
import com.trecholog.trecholog_core.exception.OsrmException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class OsrmClient {

    private static final Logger log = LoggerFactory.getLogger(OsrmClient.class);
    private final RestClient client;
    private final OsrmProperties properties;
    private long proximaConsultaNanos;
    private Instant bloqueadoAte = Instant.MIN;

    public OsrmClient(@Qualifier("osrmRestClient") RestClient client, OsrmProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    public synchronized <T> T consultar(URI uri, Class<T> tipo) {
        if (!properties.habilitado()) {
            throw new OsrmException(HttpStatus.SERVICE_UNAVAILABLE, "Integração OSRM desabilitada. Configure OSRM_BASE_URL e OSRM_ENABLED.");
        }

        if (Instant.now().isBefore(bloqueadoAte)) {
            throw new OsrmException(HttpStatus.SERVICE_UNAVAILABLE, "OSRM temporariamente bloqueado. Tente novamente mais tarde.");
        }

        try {
            long espera = proximaConsultaNanos - System.nanoTime();
            if (proximaConsultaNanos != 0 && espera > 0) {
                Thread.sleep(Duration.ofNanos(espera));
            }
            proximaConsultaNanos = System.nanoTime() + properties.intervaloRequisicoes().toNanos();
            return client.get().uri(uri).header(HttpHeaders.USER_AGENT, properties.userAgent())
                    .accept(MediaType.APPLICATION_JSON).retrieve().body(tipo);
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 429 || status == 403) {
                bloqueadoAte = retryAfter(exception.getResponseHeaders());
            }
            log.warn("OSRM respondeu HTTP {}.", status);
            throw new OsrmException(status == 429 || status == 403 ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY, "OSRM respondeu HTTP " + status + ". Tente novamente posteriormente.");
        } catch (RestClientException | IllegalArgumentException exception) {
            log.warn("Falha de conexão ou resposta inválida do OSRM: {}.", exception.getClass().getSimpleName());
            throw new OsrmException(HttpStatus.BAD_GATEWAY, "Falha de conexão, timeout ou resposta inválida do OSRM.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new OsrmException(HttpStatus.SERVICE_UNAVAILABLE, "Consulta OSRM interrompida.");
        }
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
                } catch (java.time.format.DateTimeParseException ignored) {
                    return Instant.now().plusSeconds(60);
                }
            }
        }

        return Instant.now().plusSeconds(60);
    }
}
