package br.com.radartricolor.persistence.content;

import static br.com.radartricolor.persistence.jooq.Tables.CONTENT_ITEM;
import static br.com.radartricolor.persistence.jooq.Tables.SOURCE;
import static br.com.radartricolor.persistence.support.Json.jsonb;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentInstant;

import br.com.radartricolor.core.content.ContentItem;
import br.com.radartricolor.core.content.port.ContentRepository;
import br.com.radartricolor.persistence.jooq.tables.records.ContentItemRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.InsertValuesStep14;

/**
 * Grava itens com INSERT ... ON CONFLICT (url_hash) DO UPDATE em lotes, numa única transação. Rodar
 * a coleta duas vezes no mesmo dia não duplica nada.
 */
public class JooqContentRepository implements ContentRepository {

  static final int BATCH_SIZE = 500;

  private final DSLContext dsl;

  public JooqContentRepository(DSLContext dsl) {
    this.dsl = dsl;
  }

  @Override
  public int upsertAll(List<ContentItem> items) {
    if (items.isEmpty()) {
      return 0;
    }
    return dsl.transactionResult(
        tx -> {
          DSLContext db = tx.dsl();
          Map<String, Long> sourceIds =
              db.select(SOURCE.CODE, SOURCE.ID).from(SOURCE).fetchMap(SOURCE.CODE, SOURCE.ID);
          int affected = 0;
          for (int i = 0; i < items.size(); i += BATCH_SIZE) {
            affected +=
                upsertBatch(
                    db, sourceIds, items.subList(i, Math.min(i + BATCH_SIZE, items.size())));
          }
          return affected;
        });
  }

  private int upsertBatch(DSLContext db, Map<String, Long> sourceIds, List<ContentItem> batch) {
    InsertValuesStep14<
            ContentItemRecord,
            String,
            Long,
            Long,
            String,
            String,
            String,
            String,
            String,
            String,
            String,
            java.time.Instant,
            String,
            org.jooq.JSONB,
            org.jooq.JSONB>
        insert =
            db.insertInto(
                CONTENT_ITEM,
                CONTENT_ITEM.TYPE,
                CONTENT_ITEM.SOURCE_ID,
                CONTENT_ITEM.INFLUENCER_ID,
                CONTENT_ITEM.EXTERNAL_ID,
                CONTENT_ITEM.URL,
                CONTENT_ITEM.URL_HASH,
                CONTENT_ITEM.TITLE,
                CONTENT_ITEM.SUMMARY,
                CONTENT_ITEM.AUTHOR,
                CONTENT_ITEM.IMAGE_URL,
                CONTENT_ITEM.PUBLISHED_AT,
                CONTENT_ITEM.STORY_CLUSTER_ID,
                CONTENT_ITEM.METRICS,
                CONTENT_ITEM.EXTRA);

    List<String> unknown = new ArrayList<>();
    for (ContentItem item : batch) {
      Long sourceId = sourceIds.get(item.sourceCode());
      if (sourceId == null) {
        unknown.add(item.sourceCode());
        continue;
      }
      insert =
          insert.values(
              item.type().name(),
              sourceId,
              item.influencerId(),
              item.externalId(),
              item.url().value(),
              item.urlHash(),
              item.title(),
              item.summary(),
              item.author(),
              item.imageUrl(),
              item.publishedAt(),
              item.storyClusterId(),
              jsonb(item.metrics()),
              jsonb(item.extra()));
    }
    if (!unknown.isEmpty()) {
      throw new IllegalStateException(
          "Fonte sem cadastro na tabela source: " + unknown.stream().distinct().toList());
    }

    var excluded = CONTENT_ITEM.as("excluded");
    return insert
        .onConflict(CONTENT_ITEM.URL_HASH)
        .doUpdate()
        .set(CONTENT_ITEM.TITLE, excluded.TITLE)
        .set(CONTENT_ITEM.SUMMARY, excluded.SUMMARY)
        .set(CONTENT_ITEM.AUTHOR, excluded.AUTHOR)
        .set(CONTENT_ITEM.IMAGE_URL, coalesce(excluded.IMAGE_URL, CONTENT_ITEM.IMAGE_URL))
        .set(CONTENT_ITEM.METRICS, excluded.METRICS)
        .set(CONTENT_ITEM.EXTRA, excluded.EXTRA)
        // o grupo de uma notícia já gravada não muda: novas versões entram no grupo existente
        .set(
            CONTENT_ITEM.STORY_CLUSTER_ID,
            coalesce(CONTENT_ITEM.STORY_CLUSTER_ID, excluded.STORY_CLUSTER_ID))
        .set(CONTENT_ITEM.UPDATED_AT, currentInstant())
        .execute();
  }
}
