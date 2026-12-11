package br.com.radartricolor.core.collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.radartricolor.core.collection.port.RunRepository;
import br.com.radartricolor.core.collection.port.SourceCollector;
import br.com.radartricolor.core.content.ContentItem;
import br.com.radartricolor.core.content.ContentType;
import br.com.radartricolor.core.content.Deduplicator;
import br.com.radartricolor.core.content.Keyword;
import br.com.radartricolor.core.content.RawItem;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RunDailyCollectionTest {

  private static final Instant NOW = Instant.parse("2026-12-09T09:00:00Z");

  private final FakeRuns runs = new FakeRuns();
  private final List<ContentItem> saved = new ArrayList<>();
  private final AtomicInteger refreshes = new AtomicInteger();

  @Test
  void gravaSoOQueEhRelevanteENaJanelaERegistraSucesso() {
    runs.lastEnd = Optional.of(NOW.minus(Duration.ofDays(1)));
    SourceCollector rss =
        collector(
            "rss",
            List.of(
                raw("1", "São Paulo FC vence", NOW.minusSeconds(60)),
                raw("2", "Palmeiras perde", NOW.minusSeconds(60)),
                raw("3", "SPFC antigo", NOW.minus(Duration.ofDays(3)))));

    RunResult result = useCase(rss).execute();

    assertThat(result.status()).isEqualTo(RunStatus.SUCCESS);
    assertThat(saved).extracting(ContentItem::externalId).containsExactly("1");
    assertThat(result.sources().get("rss"))
        .isEqualTo(new SourceStats(3, 1, result.sources().get("rss").durationMillis(), null));
    assertThat(runs.window.from()).isEqualTo(NOW.minus(Duration.ofDays(1)));
    assertThat(runs.finalStatus).isEqualTo(RunStatus.SUCCESS);
    assertThat(refreshes).hasValue(1);
  }

  @Test
  void fonteQueFalhaViraParcialSemDerrubarAsOutras() {
    SourceCollector ok = collector("rss", List.of(raw("1", "SPFC", NOW)));
    SourceCollector broken =
        new SourceCollector() {
          @Override
          public String name() {
            return "youtube";
          }

          @Override
          public List<RawItem> collect(CollectionWindow window) {
            throw new IllegalStateException("cota estourada");
          }
        };

    RunResult result = useCase(ok, broken).execute();

    assertThat(result.status()).isEqualTo(RunStatus.PARTIAL);
    assertThat(saved).hasSize(1);
    assertThat(result.sources().get("youtube").error()).contains("cota estourada");
  }

  @Test
  void fonteLentaEstouraOTimeout() {
    SourceCollector slow =
        new SourceCollector() {
          @Override
          public String name() {
            return "lenta";
          }

          @Override
          public List<RawItem> collect(CollectionWindow window) throws Exception {
            Thread.sleep(5_000);
            return List.of();
          }
        };

    RunResult result = useCase(slow).execute();

    assertThat(result.status()).isEqualTo(RunStatus.FAILED);
    assertThat(result.sources().get("lenta").error()).isEqualTo("timeout");
    assertThat(refreshes).hasValue(0);
  }

  @Test
  void primeiraExecucaoUsaJanelaInicial() {
    useCase().execute();
    assertThat(runs.window.from()).isEqualTo(NOW.minus(Duration.ofDays(2)));
  }

  @Test
  void abortaQuandoJaHaExecucaoEmAndamento() {
    runs.busy = true;
    assertThatThrownBy(() -> useCase().execute()).isInstanceOf(RunAlreadyInProgressException.class);
  }

  private RunDailyCollection useCase(SourceCollector... collectors) {
    return new RunDailyCollection(
        List.of(collectors),
        runs,
        items -> {
          saved.addAll(items);
          return items.size();
        },
        () ->
            List.of(
                new Keyword("SPFC", Keyword.Polarity.INCLUDE),
                new Keyword("São Paulo FC", Keyword.Polarity.INCLUDE)),
        refreshes::incrementAndGet,
        new Deduplicator(0.6),
        Clock.fixed(NOW, ZoneOffset.UTC),
        new RunDailyCollection.Settings(
            Duration.ofMillis(300), Duration.ofDays(2), Duration.ofDays(7)));
  }

  private static SourceCollector collector(String name, List<RawItem> items) {
    return new SourceCollector() {
      @Override
      public String name() {
        return name;
      }

      @Override
      public List<RawItem> collect(CollectionWindow window) {
        return items;
      }
    };
  }

  private static RawItem raw(String id, String title, Instant publishedAt) {
    return new RawItem(
        "ge",
        ContentType.NEWS,
        id,
        "https://ge.globo.com/" + id,
        title,
        null,
        null,
        null,
        publishedAt,
        false,
        null,
        null);
  }

  private static final class FakeRuns implements RunRepository {
    Optional<Instant> lastEnd = Optional.empty();
    boolean busy;
    CollectionWindow window;
    RunStatus finalStatus;

    @Override
    public Optional<Instant> lastCompletedWindowEnd() {
      return lastEnd;
    }

    @Override
    public OptionalLong start(CollectionWindow window, Instant startedAt, Instant staleBefore) {
      this.window = window;
      return busy ? OptionalLong.empty() : OptionalLong.of(42);
    }

    @Override
    public void finish(
        long runId,
        RunStatus status,
        Instant finishedAt,
        int saved,
        Map<String, SourceStats> sources) {
      this.finalStatus = status;
    }
  }
}
