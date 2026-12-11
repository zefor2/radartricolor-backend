package br.com.radartricolor.persistence.readmodel;

import br.com.radartricolor.core.collection.port.ReadModelRefresher;
import java.util.List;
import java.util.logging.Logger;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

/**
 * Roda REFRESH MATERIALIZED VIEW CONCURRENTLY em cada view, na ordem dada, fora da transação de
 * escrita. As views (mv_feed, mv_video_detail, mv_influencer_card, mv_home_summary) chegam na
 * migração V3; até lá a lista fica vazia.
 */
public class MaterializedViewRefresher implements ReadModelRefresher {

  private static final Logger LOG = Logger.getLogger(MaterializedViewRefresher.class.getName());

  private final DSLContext dsl;
  private final List<String> views;
  private final int statementTimeoutSeconds;

  public MaterializedViewRefresher(
      DSLContext dsl, List<String> views, int statementTimeoutSeconds) {
    for (String view : views) {
      if (!view.matches("[a-z_][a-z0-9_]*")) {
        throw new IllegalArgumentException("Nome de view inválido: " + view);
      }
    }
    this.dsl = dsl;
    this.views = List.copyOf(views);
    this.statementTimeoutSeconds = statementTimeoutSeconds;
  }

  @Override
  public void refreshAll() {
    for (String view : views) {
      long start = System.nanoTime();
      dsl.transaction(
          tx -> {
            tx.dsl().execute("SET LOCAL statement_timeout = '" + statementTimeoutSeconds + "s'");
            tx.dsl().execute("REFRESH MATERIALIZED VIEW CONCURRENTLY " + DSL.name(view).toString());
          });
      LOG.info(
          () ->
              "View " + view + " atualizada em " + (System.nanoTime() - start) / 1_000_000 + " ms");
    }
  }
}
