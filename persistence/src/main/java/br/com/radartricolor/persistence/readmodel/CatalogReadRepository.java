package br.com.radartricolor.persistence.readmodel;

import static br.com.radartricolor.persistence.jooq.Tables.CONTENT_ITEM;
import static br.com.radartricolor.persistence.jooq.Tables.INFLUENCER;
import static br.com.radartricolor.persistence.jooq.Tables.SOURCE;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.impl.DSL;

/** Leituras de cadastros: fontes e influenciadores. */
public class CatalogReadRepository {

  public record SourceView(String code, String name, String kind, String baseUrl, long items) {}

  public record InfluencerView(
      String slug,
      String name,
      String bio,
      String avatarUrl,
      String youtubeChannelId,
      String blueskyHandle,
      Map<String, Object> links,
      long items) {}

  private final DSLContext dsl;

  public CatalogReadRepository(DSLContext dsl) {
    this.dsl = dsl;
  }

  /** Fontes habilitadas com a contagem de itens coletados. */
  public List<SourceView> sources() {
    var count = DSL.count(CONTENT_ITEM.ID);
    return dsl.select(SOURCE.CODE, SOURCE.NAME, SOURCE.KIND, SOURCE.BASE_URL, count)
        .from(SOURCE)
        .leftJoin(CONTENT_ITEM)
        .on(CONTENT_ITEM.SOURCE_ID.eq(SOURCE.ID))
        .where(SOURCE.ENABLED.isTrue())
        .groupBy(SOURCE.ID)
        .orderBy(SOURCE.NAME)
        .fetch(r -> new SourceView(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
  }

  public List<InfluencerView> influencers() {
    return influencerQuery(INFLUENCER.ACTIVE.isTrue()).fetch(CatalogReadRepository::view);
  }

  public Optional<InfluencerView> influencer(String slug) {
    return influencerQuery(INFLUENCER.SLUG.eq(slug).and(INFLUENCER.ACTIVE.isTrue()))
        .fetchOptional(CatalogReadRepository::view);
  }

  private org.jooq.ResultQuery<Record> influencerQuery(org.jooq.Condition where) {
    var count = DSL.count(CONTENT_ITEM.ID).as("items");
    return dsl.select(INFLUENCER.fields())
        .select(count)
        .from(INFLUENCER)
        .leftJoin(CONTENT_ITEM)
        .on(CONTENT_ITEM.INFLUENCER_ID.eq(INFLUENCER.ID))
        .where(where)
        .groupBy(INFLUENCER.ID)
        .orderBy(INFLUENCER.NAME);
  }

  private static InfluencerView view(Record r) {
    return new InfluencerView(
        r.get(INFLUENCER.SLUG),
        r.get(INFLUENCER.NAME),
        r.get(INFLUENCER.BIO),
        r.get(INFLUENCER.AVATAR_URL),
        r.get(INFLUENCER.YOUTUBE_CHANNEL_ID),
        r.get(INFLUENCER.BLUESKY_HANDLE),
        ContentReadRepository.map(r.get(INFLUENCER.LINKS)),
        r.get("items", Long.class));
  }
}
