package com.foodcheck.foodcheck.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class PredictionClientTests {

    @Test
    void sendsPhotoAndReadsScoreAndHeatmap() throws Exception {
        var upstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var received = new AtomicReference<String>();
        upstream.createContext("/predict", exchange -> {
            try (exchange) {
                received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
                byte[] body = """
                        {"prediction":"forged","forgedScore":0.75,"width":1,"height":2,"heatmapDataUrl":"data:image/png;base64,TEST"}
                        """.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        upstream.start();
        try {
            var client = new PredictionClient(RestClient.builder(),
                    "http://127.0.0.1:" + upstream.getAddress().getPort(), Duration.ofSeconds(5));
            var result = client.predict(new MockMultipartFile("image", "a.jpg", "image/jpeg",
                    "photo-bytes".getBytes(StandardCharsets.UTF_8)), new RegionBox(0.25, 0.5, 0.5, 0.25));

            assertThat(result.forgedScore()).isEqualTo(0.75);
            assertThat(result.heatmapDataUrl()).isEqualTo("data:image/png;base64,TEST");
            assertThat(received.get()).contains("name=\"image\"").contains("photo-bytes")
                    .contains("name=\"boxX\"").contains("0.25").contains("name=\"boxH\"");
        } finally {
            upstream.stop(0);
        }
    }

    @Test
    void unreachableServerBecomes503() {
        var client = new PredictionClient(RestClient.builder(), "http://127.0.0.1:1", Duration.ofSeconds(2));
        assertThatThrownBy(() -> client.predict(new MockMultipartFile("image", new byte[]{1}), null))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(503));
    }
}
