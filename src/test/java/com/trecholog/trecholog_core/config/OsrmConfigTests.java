package com.trecholog.trecholog_core.config;

import com.sun.net.httpserver.HttpServer;
import com.trecholog.trecholog_core.dto.optimization.OsrmTableResponse;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class OsrmConfigTests {

    @Test
    void deveSolicitarRespostaSemCompressaoAoServidorOsrm() throws Exception {
        var encoding = new AtomicReference<String>();
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/table/v1/driving/0,0;1,1", exchange -> {
            encoding.set(exchange.getRequestHeaders().getFirst("Accept-Encoding"));
            byte[] corpo = """
                    {"code":"Ok","durations":[[0,20],[30,0]],"distances":[[0,100],[200,0]],
                     "sources":[],"destinations":[]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, corpo.length);
            exchange.getResponseBody().write(corpo);
            exchange.close();
        });
        servidor.start();
        try {
            var url = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort());
            var properties = new OsrmProperties(true, url, "Trecholog-Test/1.0", "driving",
                    Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ZERO, 100, 300, 100);
            var resposta = new OsrmConfig().osrmRestClient(properties).get()
                    .uri(url.resolve("/table/v1/driving/0,0;1,1")).retrieve().body(OsrmTableResponse.class);

            assertThat(encoding.get()).isEqualTo("identity");
            assertThat(resposta.code()).isEqualTo("Ok");
            assertThat(resposta.durations()[0][1]).isEqualTo(20);
            assertThat(resposta.distances()[1][0]).isEqualTo(200);
        } finally {
            servidor.stop(0);
        }
    }
}
