package com.trecholog.trecholog_core.support;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

public final class NominatimServidorFixture implements AutoCloseable {

    public static final String RESPOSTA_VALIDA = """
            [{"lat":"-23.5500000","lon":"-46.6300000","display_name":"Rua X, 120",
              "address":{"house_number":"120","road":"Rua X","city":"São Paulo","suburb":"Centro",
                         "state":"São Paulo","postcode":"01001-000","country_code":"br"}}]
            """;
    private final HttpServer servidor;
    private final java.util.concurrent.ExecutorService executor = Executors.newCachedThreadPool();
    private final List<Requisicao> requisicoes = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String corpo = RESPOSTA_VALIDA;
    private volatile String retryAfter;
    private volatile long atrasoMillis;

    public NominatimServidorFixture() {
        try {
            servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.setExecutor(executor);
            servidor.createContext("/search", exchange -> {
                requisicoes.add(new Requisicao(exchange.getRequestURI(),
                        exchange.getRequestHeaders().getFirst("User-Agent"), System.nanoTime()));
                try {
                    if (atrasoMillis > 0) {
                        Thread.sleep(atrasoMillis);
                    }
                    byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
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
            servidor.createContext("/", exchange -> {
                exchange.sendResponseHeaders(501, -1);
                exchange.close();
            });
            servidor.start();
        } catch (IOException exception) {
            executor.shutdownNow();
            throw new IllegalStateException("Não foi possível iniciar o mock HTTP local.", exception);
        }
    }

    public URI url() {
        return URI.create("http://127.0.0.1:" + servidor.getAddress().getPort());
    }

    public void responder(int status, String corpo) {
        this.status = status;
        this.corpo = corpo;
    }

    public void retryAfter(String valor) {
        this.retryAfter = valor;
    }

    public void atrasar(long millis) {
        this.atrasoMillis = millis;
    }

    public List<Requisicao> requisicoes() {
        return List.copyOf(requisicoes);
    }

    public void reiniciar() {
        status = 200;
        corpo = RESPOSTA_VALIDA;
        retryAfter = null;
        atrasoMillis = 0;
        requisicoes.clear();
    }

    @Override
    public void close() {
        servidor.stop(0);
        executor.shutdownNow();
    }

    public record Requisicao(URI uri, String userAgent, long inicioNanos) {
    }
}
