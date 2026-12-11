package br.com.radartricolor.persistence.collection;

import static br.com.radartricolor.persistence.jooq.Tables.COLLECTION_RUN;
import static br.com.radartricolor.persistence.support.Json.jsonb;

import br.com.radartricolor.core.collection.CollectionWindow;
import br.com.radartricolor.core.collection.RunStatus;
import br.com.radartricolor.core.collection.SourceStats;
import br.com.radartricolor.core.collection.port.RunRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.jooq.DSLContext;

public class JooqRunRepository implements RunRepository {

  /** Chave do advisory lock que serializa o início das execuções. */
  static final long START_LOCK_KEY = 0x5AD7_7210L;

  private final DSLContext dsl;

  public JooqRunRepository(DSLContext dsl) {
    this.dsl = dsl;
  }

  @Override
  public Optional<Instant> lastCompletedWindowEnd() {
    return dsl.select(COLLECTION_RUN.WINDOW_TO)
        .from(COLLECTION_RUN)
        .where(COLLECTION_RUN.STATUS.in(RunStatus.SUCCESS.name(), RunStatus.PARTIAL.name()))
        .orderBy(COLLECTION_RUN.WINDOW_TO.desc())
        .limit(1)
        .fetchOptional(COLLECTION_RUN.WINDOW_TO);
  }

  @Override
  public OptionalLong start(CollectionWindow window, Instant startedAt, Instant staleBefore) {
    return dsl.transactionResult(
        tx -> {
          DSLContext db = tx.dsl();
          // Dois coletores disparados ao mesmo tempo não passam juntos daqui.
          db.execute("SELECT pg_advisory_xact_lock(?)", START_LOCK_KEY);
          boolean running =
              db.fetchExists(
                  COLLECTION_RUN,
                  COLLECTION_RUN
                      .STATUS
                      .eq(RunStatus.RUNNING.name())
                      .and(COLLECTION_RUN.STARTED_AT.gt(staleBefore)));
          if (running) {
            return OptionalLong.empty();
          }
          // Execuções RUNNING antigas morreram sem fechar (processo derrubado): marca como FAILED.
          db.update(COLLECTION_RUN)
              .set(COLLECTION_RUN.STATUS, RunStatus.FAILED.name())
              .set(COLLECTION_RUN.FINISHED_AT, startedAt)
              .where(COLLECTION_RUN.STATUS.eq(RunStatus.RUNNING.name()))
              .execute();
          Long id =
              db.insertInto(COLLECTION_RUN)
                  .set(COLLECTION_RUN.STARTED_AT, startedAt)
                  .set(COLLECTION_RUN.STATUS, RunStatus.RUNNING.name())
                  .set(COLLECTION_RUN.WINDOW_FROM, window.from())
                  .set(COLLECTION_RUN.WINDOW_TO, window.to())
                  .returning(COLLECTION_RUN.ID)
                  .fetchOne(COLLECTION_RUN.ID);
          return OptionalLong.of(id);
        });
  }

  @Override
  public void finish(
      long runId,
      RunStatus status,
      Instant finishedAt,
      int saved,
      Map<String, SourceStats> sources) {
    Map<String, Object> stats = new LinkedHashMap<>();
    stats.put("saved", saved);
    Map<String, Object> perSource = new LinkedHashMap<>();
    sources.forEach(
        (name, s) -> {
          Map<String, Object> m = new LinkedHashMap<>();
          m.put("fetched", s.fetched());
          m.put("accepted", s.accepted());
          m.put("durationMillis", s.durationMillis());
          if (s.error() != null) {
            m.put("error", s.error());
          }
          perSource.put(name, m);
        });
    stats.put("sources", perSource);
    stats.put(
        "failedSources",
        sources.entrySet().stream()
            .filter(e -> !e.getValue().ok())
            .map(Map.Entry::getKey)
            .toList());

    dsl.update(COLLECTION_RUN)
        .set(COLLECTION_RUN.STATUS, status.name())
        .set(COLLECTION_RUN.FINISHED_AT, finishedAt)
        .set(COLLECTION_RUN.STATS, jsonb(stats))
        .where(COLLECTION_RUN.ID.eq(runId))
        .execute();
  }

  /** Usado pelos testes e, depois, pelo /status da API. */
  public List<String> statusesNewestFirst() {
    return dsl.select(COLLECTION_RUN.STATUS)
        .from(COLLECTION_RUN)
        .orderBy(COLLECTION_RUN.STARTED_AT.desc(), COLLECTION_RUN.ID.desc())
        .fetch(COLLECTION_RUN.STATUS);
  }
}
