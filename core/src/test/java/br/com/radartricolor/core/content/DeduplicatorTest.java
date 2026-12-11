package br.com.radartricolor.core.content;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeduplicatorTest {

  private final Deduplicator dedup = new Deduplicator(0.6);

  @Test
  void removeUrlRepetida() {
    var a = news("ge", "1", "https://ge.globo.com/a?utm_source=x", "Título", 1);
    var b = news("ge", "2", "https://ge.globo.com/a", "Título", 2);
    assertThat(dedup.cluster(List.of(a, b))).hasSize(1);
  }

  @Test
  void agrupaMesmaNoticiaEmVeiculosDiferentes() {
    var ge =
        news(
            "ge",
            "1",
            "https://ge.globo.com/a",
            "São Paulo acerta a contratação do zagueiro Fulano",
            1);
    var uol =
        news(
            "uol",
            "9",
            "https://uol.com.br/b",
            "São Paulo acerta contratação do zagueiro Fulano",
            5);
    var outra =
        news("espn", "3", "https://espn.com.br/c", "Técnico fala após derrota no clássico", 3);

    List<ContentItem> result = dedup.cluster(List.of(uol, outra, ge));

    assertThat(result).hasSize(3);
    String clusterGe = find(result, "ge").storyClusterId();
    assertThat(clusterGe).isEqualTo(ge.urlHash()); // a mais antiga lidera o grupo
    assertThat(find(result, "uol").storyClusterId()).isEqualTo(clusterGe);
    assertThat(find(result, "espn").storyClusterId()).isNotEqualTo(clusterGe);
  }

  @Test
  void similaridadeIgualAoPgTrgm() {
    // SELECT similarity('sao paulo', 'sao paolo') devolve 0.53846157 no PostgreSQL 16
    assertThat(
            Deduplicator.similarity(
                Deduplicator.trigrams("sao paulo"), Deduplicator.trigrams("sao paolo")))
        .isCloseTo(0.53846, org.assertj.core.data.Offset.offset(0.0001));
  }

  private static ContentItem find(List<ContentItem> items, String source) {
    return items.stream().filter(i -> i.sourceCode().equals(source)).findFirst().orElseThrow();
  }

  static ContentItem news(String source, String id, String url, String title, long epochSecond) {
    return new ContentItem(
        source,
        ContentType.NEWS,
        id,
        CanonicalUrl.of(url),
        title,
        null,
        null,
        null,
        Instant.ofEpochSecond(epochSecond),
        null,
        null,
        null,
        null);
  }
}
