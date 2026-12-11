package br.com.radartricolor.core.collection;

import br.com.radartricolor.core.collection.port.ReadModelRefresher;
import br.com.radartricolor.core.collection.port.RunRepository;
import br.com.radartricolor.core.collection.port.SourceCollector;
import br.com.radartricolor.core.content.ContentItem;
import br.com.radartricolor.core.content.ContentNormalizer;
import br.com.radartricolor.core.content.Deduplicator;
import br.com.radartricolor.core.content.RawItem;
import br.com.radartricolor.core.content.RelevanceFilter;
import br.com.radartricolor.core.content.port.ContentRepository;
import br.com.radartricolor.core.content.port.KeywordRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Caso de uso do job diário: abre a execução, coleta todas as fontes em paralelo, normaliza,
 * filtra, deduplica, grava, atualiza as views de leitura e fecha a execução.
 *
 * <p>Uma fonte que falha não derruba as outras: a execução termina PARTIAL.
 */
public final class RunDailyCollection {

  private static final Logger LOG = Logger.getLogger(RunDailyCollection.class.getName());
  private static final Duration STALE_RUN = Duration.ofHours(1);

  private final List<SourceCollector> collectors;
  private final RunRepository runs;
  private final ContentRepository contents;
  private final KeywordRepository keywords;
  private final ReadModelRefresher readModel;
  private final Deduplicator deduplicator;
  private final Clock clock;
  private final Settings settings;

  /**
   * @param sourceTimeout tempo máximo de cada fonte
   * @param initialLookback tamanho da janela quando não há coleta anterior
   * @param maxLookback janela máxima, mesmo que a última coleta seja muito antiga
   */
  public record Settings(Duration sourceTimeout, Duration initialLookback, Duration maxLookback) {}

  public RunDailyCollection(
      List<SourceCollector> collectors,
      RunRepository runs,
      ContentRepository contents,
      KeywordRepository keywords,
      ReadModelRefresher readModel,
      Deduplicator deduplicator,
      Clock clock,
      Settings settings) {
    this.collectors = List.copyOf(collectors);
    this.runs = runs;
    this.contents = contents;
    this.keywords = keywords;
    this.readModel = readModel;
    this.deduplicator = deduplicator;
    this.clock = clock;
    this.settings = settings;
  }

  public RunResult execute() {
    Instant now = clock.instant();
    CollectionWindow window = window(now);
    long runId =
        runs.start(window, now, now.minus(STALE_RUN))
            .orElseThrow(RunAlreadyInProgressException::new);
    LOG.info(() -> "Coleta " + runId + " iniciada, janela " + window.from() + " a " + window.to());

    Map<String, SourceStats> stats = new LinkedHashMap<>();
    int saved = 0;
    RunStatus status;
    try {
      RelevanceFilter filter = new RelevanceFilter(keywords.findActive());
      List<ContentItem> accepted = new ArrayList<>();

      for (SourceOutcome outcome : collectAll(window)) {
        if (outcome.error() != null) {
          stats.put(outcome.name(), SourceStats.failed(outcome.millis(), outcome.error()));
          continue;
        }
        List<ContentItem> fromSource =
            outcome.items().stream()
                .filter(
                    raw -> raw.publishedAt() == null || !raw.publishedAt().isBefore(window.from()))
                .filter(filter::accept)
                .map(raw -> ContentNormalizer.normalize(raw, now))
                .flatMap(Optional::stream)
                .toList();
        accepted.addAll(fromSource);
        stats.put(
            outcome.name(),
            new SourceStats(outcome.items().size(), fromSource.size(), outcome.millis(), null));
      }

      List<ContentItem> deduped = deduplicator.cluster(accepted);
      saved = contents.upsertAll(deduped);

      boolean anyFailed = stats.values().stream().anyMatch(s -> !s.ok());
      boolean allFailed = !stats.isEmpty() && stats.values().stream().noneMatch(SourceStats::ok);
      status = allFailed ? RunStatus.FAILED : anyFailed ? RunStatus.PARTIAL : RunStatus.SUCCESS;

      if (status != RunStatus.FAILED) {
        readModel.refreshAll();
      }
    } catch (RuntimeException e) {
      LOG.log(Level.SEVERE, "Coleta " + runId + " falhou", e);
      runs.finish(runId, RunStatus.FAILED, clock.instant(), saved, stats);
      throw e;
    }

    runs.finish(runId, status, clock.instant(), saved, stats);
    RunResult result = new RunResult(runId, status, saved, stats);
    LOG.info(
        () ->
            "Coleta "
                + runId
                + " terminou "
                + result.status()
                + ", "
                + result.saved()
                + " itens gravados");
    return result;
  }

  private CollectionWindow window(Instant now) {
    Instant earliest = now.minus(settings.maxLookback());
    Instant from =
        runs.lastCompletedWindowEnd()
            .map(end -> end.isBefore(earliest) ? earliest : end)
            .orElse(now.minus(settings.initialLookback()));
    return new CollectionWindow(from.isAfter(now) ? now : from, now);
  }

  private record SourceOutcome(String name, List<RawItem> items, long millis, String error) {}

  private List<SourceOutcome> collectAll(CollectionWindow window) {
    try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Map<String, Future<SourceOutcome>> futures = new LinkedHashMap<>();
      for (SourceCollector collector : collectors) {
        futures.put(collector.name(), executor.submit(() -> collectOne(collector, window)));
      }
      long deadline = System.nanoTime() + settings.sourceTimeout().toNanos();
      List<SourceOutcome> outcomes = new ArrayList<>();
      for (var entry : futures.entrySet()) {
        String name = entry.getKey();
        Future<SourceOutcome> future = entry.getValue();
        try {
          long remaining = Math.max(deadline - System.nanoTime(), 0);
          outcomes.add(future.get(remaining, TimeUnit.NANOSECONDS));
        } catch (TimeoutException e) {
          future.cancel(true);
          LOG.warning(() -> "Fonte " + name + " passou do tempo limite");
          outcomes.add(
              new SourceOutcome(name, List.of(), settings.sourceTimeout().toMillis(), "timeout"));
        } catch (ExecutionException e) {
          outcomes.add(new SourceOutcome(name, List.of(), 0, describe(e.getCause())));
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          outcomes.add(new SourceOutcome(name, List.of(), 0, "interrompida"));
        }
      }
      return outcomes;
    }
  }

  private static SourceOutcome collectOne(SourceCollector collector, CollectionWindow window) {
    long started = System.nanoTime();
    try {
      List<RawItem> items = collector.collect(window);
      return new SourceOutcome(collector.name(), List.copyOf(items), elapsed(started), null);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return new SourceOutcome(collector.name(), List.of(), elapsed(started), "interrompida");
    } catch (Exception e) {
      LOG.log(Level.WARNING, "Fonte " + collector.name() + " falhou", e);
      return new SourceOutcome(collector.name(), List.of(), elapsed(started), describe(e));
    }
  }

  private static long elapsed(long startedNanos) {
    return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
  }

  private static String describe(Throwable t) {
    if (t == null) {
      return "erro desconhecido";
    }
    String message = t.getMessage();
    return t.getClass().getSimpleName() + (message == null ? "" : ": " + message);
  }
}
