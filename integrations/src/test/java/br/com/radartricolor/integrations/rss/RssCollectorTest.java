package br.com.radartricolor.integrations.rss;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.radartricolor.core.collection.CollectionWindow;
import br.com.radartricolor.core.content.ContentType;
import br.com.radartricolor.core.content.RawItem;
import br.com.radartricolor.integrations.resilience.ResilientSourceCollector;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class RssCollectorTest {

  private static final CollectionWindow WINDOW =
      new CollectionWindow(
          Instant.parse("2026-12-07T00:00:00Z"), Instant.parse("2026-12-09T12:00:00Z"));

  private static WireMockServer server;
  private final RestClient http = RestClient.create();

  @BeforeAll
  static void start() {
    server = new WireMockServer(wireMockConfig().dynamicPort());
    server.start();
  }

  @AfterAll
  static void stop() {
    server.stop();
  }

  @BeforeEach
  void reset() {
    server.resetAll();
  }

  @Test
  void converteRssEmItensDoDominio() throws Exception {
    serve("/ge.xml", "ge-sao-paulo.xml", 200);

    List<RawItem> items =
        new RssCollector(new RssFeed("ge", url("/ge.xml"), true), http).collect(WINDOW);

    assertThat(items).hasSize(2);
    RawItem first = items.getFirst();
    assertThat(first.sourceCode()).isEqualTo("ge");
    assertThat(first.type()).isEqualTo(ContentType.NEWS);
    assertThat(first.externalId()).isEqualTo("ge-123");
    assertThat(first.title()).isEqualTo("São Paulo acerta renovação de contrato com volante");
    assertThat(first.publishedAt()).isEqualTo(Instant.parse("2026-12-09T10:30:00Z"));
    assertThat(first.imageUrl()).isEqualTo("https://s2.glbimg.com/media.jpg");
    assertThat(first.trusted()).isTrue();
    assertThat(items.get(1).externalId()).isEqualTo(items.get(1).url()); // sem guid, usa o link
  }

  @Test
  void leAtom() throws Exception {
    serve("/atom", "atom.xml", 200);

    List<RawItem> items =
        new RssCollector(new RssFeed("spfc", url("/atom"), true), http).collect(WINDOW);

    assertThat(items)
        .singleElement()
        .satisfies(
            i -> {
              assertThat(i.url()).isEqualTo("https://www.saopaulofc.net/noticias/ingressos");
              assertThat(i.summary()).isEqualTo("Venda começa hoje para sócios.");
            });
  }

  @Test
  void retryRecuperaFalhaTemporaria() throws Exception {
    server.stubFor(
        get(urlEqualTo("/instavel"))
            .inScenario("s")
            .whenScenarioStateIs("Started")
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ok"));
    server.stubFor(
        get(urlEqualTo("/instavel"))
            .inScenario("s")
            .whenScenarioStateIs("ok")
            .willReturn(aResponse().withStatus(200).withBody(fixture("ge-sao-paulo.xml"))));

    var collector =
        new ResilientSourceCollector(
            new RssCollector(new RssFeed("ge", url("/instavel"), true), http),
            3,
            Duration.ofMillis(10));

    assertThat(collector.collect(WINDOW)).hasSize(2);
    server.verify(2, getRequestedFor(urlEqualTo("/instavel")));
  }

  @Test
  void falhaQuandoOFeedNaoEhXml() {
    server.stubFor(
        get(urlEqualTo("/html"))
            .willReturn(aResponse().withStatus(200).withBody("<html>erro</html>")));

    assertThatThrownBy(
            () -> new RssCollector(new RssFeed("ge", url("/html"), false), http).collect(WINDOW))
        .isInstanceOf(Exception.class);
  }

  private static void serve(String path, String fixture, int status) throws IOException {
    server.stubFor(
        get(urlEqualTo(path))
            .willReturn(
                aResponse()
                    .withStatus(status)
                    .withHeader("Content-Type", "application/rss+xml; charset=utf-8")
                    .withBody(fixture(fixture))));
  }

  private static byte[] fixture(String name) throws IOException {
    try (InputStream in = RssCollectorTest.class.getResourceAsStream("/fixtures/" + name)) {
      return in.readAllBytes();
    }
  }

  private static String url(String path) {
    return server.baseUrl() + path;
  }
}
