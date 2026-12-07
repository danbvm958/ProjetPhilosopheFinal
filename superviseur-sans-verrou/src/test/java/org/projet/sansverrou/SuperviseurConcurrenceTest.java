package org.projet.sansverrou;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * Le scénario de l'énoncé en HTTP : P0 et P1 envoient leur demande en même temps, Tomcat les donne
 * à deux threads différents, et comme rien ne protège la section critique les deux obtiennent F1.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(SuperviseurConcurrenceTest.ConfigBarriere.class)
class SuperviseurConcurrenceTest {

    @TestConfiguration
    static class ConfigBarriere {
        @Bean
        @Primary
        BarriereCroisement barriereCroisement() {
            return new BarriereCroisement(2);
        }
    }

    @Value("${local.server.port}")
    private int port;

    @Autowired private BarriereCroisement barriere;

    // on force HTTP/1.1 pour que chaque requête ait sa propre connexion, donc son propre thread
    private final HttpClient client =
            HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    private CompletableFuture<HttpResponse<String>> post(String chemin) {
        HttpRequest requete =
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + chemin))
                        .timeout(Duration.ofSeconds(10))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build();
        return client.sendAsync(requete, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void deuxRequetesHttpObtiennentF1() throws Exception {
        CompletableFuture<HttpResponse<String>> p0 = post("/forks/0/acquire");
        CompletableFuture<HttpResponse<String>> p1 = post("/forks/1/acquire");

        assertThat(p0.get().body()).isEqualTo("true");
        assertThat(p1.get().body()).isEqualTo("true"); // devrait être false
        // les deux requêtes sont bien passées par deux threads différents
        assertThat(barriere.threads()).hasSize(2).doesNotHaveDuplicates();
    }

    @Test
    void numeroInconnuRenvoie400() throws Exception {
        assertThat(post("/forks/7/acquire").get().statusCode()).isEqualTo(400);
        assertThat(post("/forks/-1/release").get().statusCode()).isEqualTo(400);
    }
}
