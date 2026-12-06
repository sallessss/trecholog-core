package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.config.OsrmProperties;
import com.trecholog.trecholog_core.dto.OsrmTableResponse;
import com.trecholog.trecholog_core.exception.OtimizacaoException;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.MatrizDeslocamento;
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
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class OsrmTableService {

    private static final Logger log = LoggerFactory.getLogger(OsrmTableService.class);
    private final RestClient client;
    private final OsrmProperties properties;
    private long proximaConsultaNanos;
    private Instant bloqueadoAte = Instant.MIN;

    public OsrmTableService(@Qualifier("osrmRestClient") RestClient client, OsrmProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    public synchronized MatrizDeslocamento consultar(List<CoordenadaGeografica> coordenadas) {
        if (!properties.habilitado()) {
            throw new OtimizacaoException(HttpStatus.SERVICE_UNAVAILABLE, "Integração OSRM desabilitada. Configure OSRM_BASE_URL e OSRM_ENABLED.");
        }

        if (coordenadas.size() < 2 || coordenadas.size() > properties.maxDestinos() + 1
                || coordenadas.stream().anyMatch(coordenada -> coordenada == null || !coordenada.valida())) {
            throw new OtimizacaoException(HttpStatus.UNPROCESSABLE_CONTENT, "Quantidade de destinos ou coordenadas inválidas para o OSRM.");
        }

        if (Instant.now().isBefore(bloqueadoAte)) {
            throw new OtimizacaoException(HttpStatus.SERVICE_UNAVAILABLE, "OSRM temporariamente bloqueado. Tente novamente mais tarde.");
        }

        int tamanho = coordenadas.size();
        double[][] tempos = new double[tamanho][tamanho];
        double[][] distancias = new double[tamanho][tamanho];
        int bloco = tamanho <= properties.maxCoordenadasPorConsulta()
                ? tamanho : properties.maxCoordenadasPorConsulta() / 2;

        try {
            for (int linha = 0; linha < tamanho; linha += bloco) {
                var origens = IntStream.range(linha, Math.min(linha + bloco, tamanho)).boxed().toList();
                for (int coluna = 0; coluna < tamanho; coluna += bloco) {
                    var destinos = IntStream.range(coluna, Math.min(coluna + bloco, tamanho)).boxed().toList();
                    preencherBloco(coordenadas, origens, destinos, tempos, distancias);
                }
            }
            return new MatrizDeslocamento(tempos, distancias);
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 429 || status == 403) {
                bloqueadoAte = retryAfter(exception.getResponseHeaders());
            }
            log.warn("OSRM Table respondeu HTTP {}.", status);
            throw new OtimizacaoException(status == 429 || status == 403 ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY,
                    "OSRM respondeu HTTP " + status + ". A otimização anterior foi preservada.");
        } catch (RestClientException | IllegalArgumentException exception) {
            log.warn("Falha de conexão ou resposta inválida do OSRM: {}.", exception.getClass().getSimpleName());
            throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "Falha de conexão, timeout ou resposta inválida do OSRM.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new OtimizacaoException(HttpStatus.SERVICE_UNAVAILABLE, "Consulta OSRM interrompida.");
        }
    }

    private void preencherBloco(List<CoordenadaGeografica> coordenadas, List<Integer> origens, List<Integer> destinos, double[][] tempos, double[][] distancias) throws InterruptedException {
        var indices = new ArrayList<>(origens);
        destinos.stream().filter(indice -> !indices.contains(indice)).forEach(indices::add);
        String pontos = indices.stream().map(coordenadas::get)
                .map(coordenada -> coordenada.longitude() + "," + coordenada.latitude()).collect(Collectors.joining(";"));
        var uri = UriComponentsBuilder.fromUri(properties.urlBase()).pathSegment("table", "v1", properties.perfil(), pontos)
                .queryParam("annotations", "duration,distance")
                .queryParam("sources", indicesLocais(indices, origens))
                .queryParam("destinations", indicesLocais(indices, destinos));
        aguardarIntervalo();
        var resposta = client.get().uri(uri.build().encode().toUri()).header(HttpHeaders.USER_AGENT, properties.userAgent())
                .accept(MediaType.APPLICATION_JSON).retrieve().body(OsrmTableResponse.class);
        validarResposta(resposta, origens.size(), destinos.size());

        for (int linha = 0; linha < origens.size(); linha++) {
            for (int coluna = 0; coluna < destinos.size(); coluna++) {
                tempos[origens.get(linha)][destinos.get(coluna)] = resposta.durations()[linha][coluna];
                distancias[origens.get(linha)][destinos.get(coluna)] = resposta.distances()[linha][coluna];
            }
        }
    }

    private String indicesLocais(List<Integer> indices, List<Integer> selecionados) {
        return selecionados.stream().map(indice -> Integer.toString(indices.indexOf(indice))).collect(Collectors.joining(";"));
    }

    private void aguardarIntervalo() throws InterruptedException {
        long espera = proximaConsultaNanos - System.nanoTime();

        if (proximaConsultaNanos != 0 && espera > 0) {
            Thread.sleep(Duration.ofNanos(espera));
        }

        proximaConsultaNanos = System.nanoTime() + properties.intervaloRequisicoes().toNanos();
    }

    private void validarResposta(OsrmTableResponse resposta, int linhas, int colunas) {
        if (resposta == null || !"Ok".equals(resposta.code())
                || (resposta.celulasEstimadas() != null && !resposta.celulasEstimadas().isEmpty())) {
            throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM não retornou uma matriz calculada integralmente pelas vias.");
        }

        validarMatriz(resposta.durations(), linhas, colunas);
        validarMatriz(resposta.distances(), linhas, colunas);
    }

    private void validarMatriz(Double[][] valores, int linhas, int colunas) {
        if (valores == null || valores.length != linhas) {
            throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM retornou uma matriz incompleta.");
        }

        for (Double[] linha : valores) {
            if (linha == null || linha.length != colunas) {
                throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM retornou uma matriz incompleta.");
            }
            for (Double valor : linha) {
                if (valor == null) {
                    throw new OtimizacaoException(HttpStatus.UNPROCESSABLE_CONTENT,
                            "Há pontos sem conexão pelas vias. Revise as coordenadas antes de otimizar.");
                }
                if (!Double.isFinite(valor) || valor < 0) {
                    throw new OtimizacaoException(HttpStatus.BAD_GATEWAY, "OSRM retornou custos inválidos.");
                }
            }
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
