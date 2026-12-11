package br.com.radartricolor.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.radartricolor.core.content.CanonicalUrl;
import br.com.radartricolor.core.content.ContentItem;
import br.com.radartricolor.core.content.ContentType;
import br.com.radartricolor.core.content.Keyword;
import br.com.radartricolor.persistence.content.JooqContentRepository;
import br.com.radartricolor.persistence.content.JooqKeywordRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ContentPersistenceTest extends PostgresTestSupport {

  private final JooqContentRepository repository = new JooqContentRepository(dsl);

  @Test
  void upsertEhIdempotenteEAtualizaCampos() {
    repository.upsertAll(List.of(item("1", "Título antigo", "c1")));
    repository.upsertAll(List.of(item("1", "Título novo", "c2")));

    assertThat(dsl.fetchCount(dsl.selectFrom("content_item"))).isEqualTo(1);
    var row = dsl.fetchOne("SELECT title, story_cluster_id, extra->>'k' AS k FROM content_item");
    assertThat(row.get("title")).isEqualTo("Título novo");
    assertThat(row.get("story_cluster_id")).isEqualTo("c1"); // grupo existente é mantido
    assertThat(row.get("k")).isEqualTo("v");
  }

  @Test
  void gravaEmLotesMaioresQueOTamanhoDoBatch() {
    var items =
        IntStream.range(0, 1_234)
            .mapToObj(i -> item(String.valueOf(i), "SPFC " + i, null))
            .toList();
    assertThat(repository.upsertAll(items)).isEqualTo(1_234);
  }

  @Test
  void buscaEmPortuguesIgnoraAcento() {
    repository.upsertAll(List.of(item("1", "Calleri marca e São Paulo vence", null)));
    long hits =
        dsl.fetchValue(
            org.jooq.impl.DSL.field(
                "(SELECT count(*) FROM content_item WHERE search_vector @@ websearch_to_tsquery('portuguese', immutable_unaccent(?)))",
                Long.class,
                "sao paulo calleri"));
    assertThat(hits).isEqualTo(1);
  }

  @Test
  void fonteDesconhecidaFalhaSemGravarNada() {
    var bad =
        new ContentItem(
            "nao-existe",
            ContentType.NEWS,
            "x",
            CanonicalUrl.of("https://x.com/a"),
            "t",
            null,
            null,
            null,
            Instant.now(),
            null,
            null,
            null,
            null);
    assertThatThrownBy(() -> repository.upsertAll(List.of(item("1", "ok", null), bad)))
        .hasMessageContaining("nao-existe");
    assertThat(dsl.fetchCount(dsl.selectFrom("content_item"))).isZero();
  }

  @Test
  void palavrasChaveIniciaisVemDaMigracao() {
    List<Keyword> keywords = new JooqKeywordRepository(dsl).findActive();
    assertThat(keywords).contains(new Keyword("SPFC", Keyword.Polarity.INCLUDE));
    assertThat(keywords).anyMatch(k -> k.polarity() == Keyword.Polarity.EXCLUDE);
  }

  private static ContentItem item(String id, String title, String cluster) {
    return new ContentItem(
        "ge",
        ContentType.NEWS,
        id,
        CanonicalUrl.of("https://ge.globo.com/n/" + id),
        title,
        "resumo",
        "Redação",
        null,
        Instant.parse("2026-12-09T08:00:00Z"),
        null,
        cluster,
        Map.of(),
        Map.of("k", "v"));
  }
}
