package com.trecholog.trecholog_core.support;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public final class OsrmServidorFixture implements AutoCloseable {

    private final HttpServer servidor;
    private final java.util.concurrent.ExecutorService executor = Executors.newCachedThreadPool();
    private final List<Requisicao> requisicoes = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String corpo;
    private volatile String retryAfter;
    private volatile long atrasoMillis;

    public OsrmServidorFixture() {
        try {
            servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.setExecutor(executor);
            servidor.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                if (!path.startsWith("/table/v1/") && !path.startsWith("/route/v1/")) {
                    exchange.sendResponseHeaders(501, -1);
                    exchange.close();
                    return;
                }
                requisicoes.add(new Requisicao(exchange.getRequestURI(), exchange.getRequestHeaders().getFirst("User-Agent"), System.nanoTime()));
                try {
                    if (atrasoMillis > 0) {
                        Thread.sleep(atrasoMillis);
                    }
                    String resposta = corpo == null
                            ? (path.startsWith("/route/") ? trajeto(exchange.getRequestURI()) : matriz(exchange.getRequestURI())) : corpo;
                    byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    if (retryAfter != null) {
                        exchange.getResponseHeaders().set("Retry-After", retryAfter);
                    }
                    exchange.sendResponseHeaders(status, bytes.length);
                    exchange.getResponseBody().write(bytes);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } catch (IOException ignored) {
                    // O cliente pode encerrar a conexão ao atingir o timeout.
                } finally {
                    exchange.close();
                }
            });
            servidor.start();
        } catch (IOException exception) {
            executor.shutdownNow();
            throw new IllegalStateException("Não foi possível iniciar o mock HTTP do OSRM.", exception);
        }
    }

    private String matriz(URI uri) {
        String path = uri.getPath();
        String[] pontos = path.substring(path.lastIndexOf('/') + 1).split(";");
        var parametros = Arrays.stream(URLDecoder.decode(uri.getRawQuery(), StandardCharsets.UTF_8).split("&"))
                .map(parametro -> parametro.split("=", 2)).collect(Collectors.toMap(par -> par[0], par -> par[1]));
        var origens = Arrays.stream(parametros.get("sources").split(";")).map(Integer::parseInt).toList();
        var destinos = Arrays.stream(parametros.get("destinations").split(";")).map(Integer::parseInt).toList();
        List<String> linhas = new ArrayList<>();
        for (int origem : origens) {
            List<String> valores = new ArrayList<>();
            for (int destino : destinos) {
                double longitudeOrigem = Double.parseDouble(pontos[origem].split(",")[0]);
                double longitudeDestino = Double.parseDouble(pontos[destino].split(",")[0]);
                valores.add(Double.toString(Math.abs(longitudeOrigem - longitudeDestino) * 1000));
            }
            linhas.add("[" + String.join(",", valores) + "]");
        }
        String matriz = "[" + String.join(",", linhas) + "]";
        return "{\"code\":\"Ok\",\"durations\":" + matriz + ",\"distances\":" + matriz + "}";
    }

    private String trajeto(URI uri) {
        String path = uri.getPath();
        var pontos = Arrays.stream(path.substring(path.lastIndexOf('/') + 1).split(";"))
                .map(ponto -> Arrays.stream(ponto.split(",")).map(Double::valueOf).toList()).toList();
        List<String> geometria = new ArrayList<>();
        List<String> trechos = new ArrayList<>();
        double total = 0;
        geometria.add(pontos.getFirst().toString());
        for (int indice = 1; indice < pontos.size(); indice++) {
            var anterior = pontos.get(indice - 1);
            var atual = pontos.get(indice);
            double custo = Math.abs(anterior.getFirst() - atual.getFirst()) * 1000;
            total += custo;
            trechos.add("{\"distance\":" + custo + ",\"duration\":" + custo + "}");
            geometria.add(List.of((anterior.getFirst() + atual.getFirst()) / 2,
                    (anterior.get(1) + atual.get(1)) / 2 + 0.00005).toString());
            geometria.add(atual.toString());
        }
        return "{\"code\":\"Ok\",\"routes\":[{\"distance\":" + total + ",\"duration\":" + total
                + ",\"geometry\":{\"type\":\"LineString\",\"coordinates\":[" + String.join(",", geometria)
                + "]},\"legs\":[" + String.join(",", trechos) + "]}]}";
    }

    public URI url() {
        return URI.create("http://127.0.0.1:" + servidor.getAddress().getPort());
    }

    public void responder(int status, String corpo) {
        this.status = status;
        this.corpo = corpo;
    }

    public void reiniciar() {
        status = 200;
        corpo = null;
        retryAfter = null;
        atrasoMillis = 0;
        requisicoes.clear();
    }

    public void atraso(long millis) {
        atrasoMillis = millis;
    }

    public void retryAfter(String valor) {
        retryAfter = valor;
    }

    public List<Requisicao> requisicoes() {
        return List.copyOf(requisicoes);
    }

    @Override
    public void close() {
        servidor.stop(0);
        executor.shutdownNow();
    }

    public record Requisicao(URI uri, String userAgent, long instanteNanos) {
    }
}
