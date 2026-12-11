package br.com.radartricolor.core.content;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ContentNormalizerTest {

  private static final Instant NOW = Instant.parse("2026-12-09T09:00:00Z");

  @Test
  void limpaHtmlUsaUrlComoIdEDataDaColetaQuandoFaltam() {
    var raw =
        new RawItem(
            "ge",
            ContentType.NEWS,
            null,
            "https://ge.globo.com/a?utm_source=rss",
            "<b>São Paulo</b> &amp; Cia",
            "<p>Resumo&nbsp;aqui</p>",
            " ",
            null,
            null,
            false,
            null,
            null);

    ContentItem item = ContentNormalizer.normalize(raw, NOW).orElseThrow();

    assertThat(item.title()).isEqualTo("São Paulo & Cia");
    assertThat(item.summary()).isEqualTo("Resumo aqui");
    assertThat(item.externalId()).isEqualTo("https://ge.globo.com/a");
    assertThat(item.publishedAt()).isEqualTo(NOW);
    assertThat(item.author()).isNull();
  }

  @Test
  void descartaUrlInvalida() {
    var raw =
        new RawItem(
            "ge",
            ContentType.NEWS,
            "1",
            "javascript:alert(1)",
            "x",
            null,
            null,
            null,
            NOW,
            false,
            null,
            null);
    assertThat(ContentNormalizer.normalize(raw, NOW)).isEmpty();
  }

  @Test
  void dataNoFuturoViraDataDaColeta() {
    var raw =
        new RawItem(
            "ge",
            ContentType.NEWS,
            "1",
            "https://ge.globo.com/a",
            "x",
            null,
            null,
            null,
            NOW.plusSeconds(3600),
            false,
            null,
            null);
    assertThat(ContentNormalizer.normalize(raw, NOW).orElseThrow().publishedAt()).isEqualTo(NOW);
  }
}
