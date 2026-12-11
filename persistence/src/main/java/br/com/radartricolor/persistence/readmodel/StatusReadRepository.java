package br.com.radartricolor.persistence.readmodel;

import static br.com.radartricolor.persistence.jooq.Tables.COLLECTION_RUN;

import java.time.Instant;
import java.util.Optional;
import org.jooq.DSLContext;

/** Leitura fina para GET /api/v1/status: última coleta concluída. */
public class StatusReadRepository {

  /** Última execução concluída (SUCCESS ou PARTIAL). */
  public record LastRun(long id, String status, Instant startedAt, Instant finishedAt) {}

  private final DSLContext dsl;

  public StatusReadRepository(DSLContext dsl) {
    this.dsl = dsl;
  }

  public Optional<LastRun> lastCompletedRun() {
    return dsl.select(
            COLLECTION_RUN.ID,
            COLLECTION_RUN.STATUS,
            COLLECTION_RUN.STARTED_AT,
            COLLECTION_RUN.FINISHED_AT)
        .from(COLLECTION_RUN)
        .where(COLLECTION_RUN.STATUS.in("SUCCESS", "PARTIAL"))
        .orderBy(COLLECTION_RUN.STARTED_AT.desc())
        .limit(1)
        .fetchOptional(r -> new LastRun(r.value1(), r.value2(), r.value3(), r.value4()));
  }
}
