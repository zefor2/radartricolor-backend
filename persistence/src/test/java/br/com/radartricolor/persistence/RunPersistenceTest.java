package br.com.radartricolor.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.radartricolor.core.collection.CollectionWindow;
import br.com.radartricolor.core.collection.RunStatus;
import br.com.radartricolor.core.collection.SourceStats;
import br.com.radartricolor.persistence.collection.JooqRunRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RunPersistenceTest extends PostgresTestSupport {

  private static final Instant T0 = Instant.parse("2026-12-09T09:00:00Z");
  private final JooqRunRepository runs = new JooqRunRepository(dsl);

  @Test
  void naoDeixaDuasExecucoesSimultaneas() {
    var window = new CollectionWindow(T0.minus(Duration.ofDays(1)), T0);
    assertThat(runs.start(window, T0, T0.minus(Duration.ofHours(1)))).isPresent();
    assertThat(runs.start(window, T0.plusSeconds(60), T0.minus(Duration.ofHours(1)))).isEmpty();
  }

  @Test
  void execucaoTravadaHaMaisDeUmaHoraViraFailedENaoBloqueia() {
    var window = new CollectionWindow(T0.minus(Duration.ofDays(1)), T0);
    runs.start(window, T0, T0.minus(Duration.ofHours(1)));
    Instant later = T0.plus(Duration.ofHours(2));

    assertThat(runs.start(window, later, later.minus(Duration.ofHours(1)))).isPresent();
    assertThat(runs.statusesNewestFirst()).containsExactly("RUNNING", "FAILED");
  }

  @Test
  void fechaExecucaoComEstatisticasEUsaJanelaNaProxima() {
    var window = new CollectionWindow(T0.minus(Duration.ofDays(1)), T0);
    long id = runs.start(window, T0, T0.minus(Duration.ofHours(1))).orElseThrow();
    runs.finish(
        id,
        RunStatus.PARTIAL,
        T0.plusSeconds(90),
        10,
        Map.of(
            "rss", new SourceStats(12, 10, 800, null), "youtube", SourceStats.failed(5, "boom")));

    assertThat(runs.lastCompletedWindowEnd()).contains(T0);
    var stats =
        dsl.fetchOne(
            "SELECT stats->>'saved' AS saved, stats->'sources'->'youtube'->>'error' AS err, stats->'failedSources'->>0 AS f FROM collection_run");
    assertThat(stats.get("saved")).isEqualTo("10");
    assertThat(stats.get("err")).isEqualTo("boom");
    assertThat(stats.get("f")).isEqualTo("youtube");
  }
}
