package br.com.radartricolor.collector;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.radartricolor.core.collection.RunDailyCollection;
import br.com.radartricolor.core.collection.RunResult;
import br.com.radartricolor.core.collection.RunStatus;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.io.InputStream;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Uma execução completa: feeds servidos pelo WireMock, PostgreSQL real, Flyway e jOOQ de verdade.
 * Usa Testcontainers, ou RADAR_TEST_JDBC_URL quando definido.
 */
@EnabledIf("databaseAvailable")
@SpringBootTest(
    properties = {"radar.collector.run-on-startup=false", "radar.collector.flyway-migrate=true"})
class CollectorEndToEndTest {

  static WireMockServer feeds = new WireMockServer(wireMockConfig().dynamicPort());
  static PostgreSQLContainer postgres;

  @Autowired RunDailyCollection runDailyCollection;
  @Autowired DSLContext dsl;

  static boolean databaseAvailable() {
    return System.getenv("RADAR_TEST_JDBC_URL") != null
        || DockerClientFactory.instance().isDockerAvailable();
  }

  @BeforeAll
  static void startFeeds() throws Exception {
    feeds.start();
    byte[] ge;
    try (InputStream in =
        CollectorEndToEndTest.class.getResourceAsStream("/fixtures/ge-sao-paulo.xml")) {
      ge = in.readAllBytes();
    }
    feeds.stubFor(get(urlEqualTo("/ge")).willReturn(aResponse().withStatus(200).withBody(ge)));
    feeds.stubFor(get(urlEqualTo("/fora")).willReturn(aResponse().withStatus(500)));
  }

  @AfterAll
  static void stop() {
    feeds.stop();
    if (postgres != null) {
      postgres.stop();
    }
  }

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    String url = System.getenv("RADAR_TEST_JDBC_URL");
    if (url != null) {
      registry.add("spring.datasource.url", () -> url);
      registry.add(
          "spring.datasource.username",
          () -> System.getenv().getOrDefault("RADAR_TEST_DB_USER", "postgres"));
      registry.add(
          "spring.datasource.password",
          () -> System.getenv().getOrDefault("RADAR_TEST_DB_PASSWORD", ""));
      registry.add("spring.flyway.clean-disabled", () -> "false");
      registry.add("spring.flyway.clean-on-validation-error", () -> "false");
    } else {
      postgres = new PostgreSQLContainer("postgres:16-alpine");
      postgres.start();
      registry.add("spring.datasource.url", postgres::getJdbcUrl);
      registry.add("spring.datasource.username", postgres::getUsername);
      registry.add("spring.datasource.password", postgres::getPassword);
    }
    registry.add("radar.collection.initial-lookback", () -> "36500d");
    registry.add("radar.collection.max-lookback", () -> "36500d");
    registry.add("radar.collection.retry-attempts", () -> "2");
    registry.add("radar.collection.retry-backoff", () -> "10ms");
    registry.add("radar.sources.rss.feeds[0].source", () -> "ge");
    registry.add("radar.sources.rss.feeds[0].url", () -> feeds.baseUrl() + "/ge");
    registry.add("radar.sources.rss.feeds[0].trusted", () -> "true");
    registry.add("radar.sources.rss.feeds[1].source", () -> "uol");
    registry.add("radar.sources.rss.feeds[1].url", () -> feeds.baseUrl() + "/fora");
  }

  @Test
  void coletaGravaEhIdempotenteEMarcaParcialQuandoUmFeedCai() {
    dsl.execute("TRUNCATE content_item, collection_run RESTART IDENTITY CASCADE");

    RunResult first = runDailyCollection.execute();
    RunResult second = runDailyCollection.execute();

    assertThat(first.status()).isEqualTo(RunStatus.PARTIAL);
    assertThat(first.sources().get("rss:ge").accepted()).isEqualTo(2);
    assertThat(first.sources().get("rss:uol").error()).isNotBlank();
    assertThat(second.status()).isEqualTo(RunStatus.PARTIAL);
    assertThat(dsl.fetchCount(dsl.selectFrom("content_item"))).isEqualTo(2);
    assertThat(dsl.fetchCount(dsl.selectFrom("collection_run").where("status = 'PARTIAL'")))
        .isEqualTo(2);
    assertThat(
            dsl.fetchValue(
                org.jooq.impl.DSL.field(
                    "(SELECT url FROM content_item WHERE external_id = 'ge-123')", String.class)))
        .isEqualTo(
            "https://ge.globo.com/futebol/times/sao-paulo/noticia/2026/12/09/sao-paulo-acerta-renovacao.ghtml");
  }
}
