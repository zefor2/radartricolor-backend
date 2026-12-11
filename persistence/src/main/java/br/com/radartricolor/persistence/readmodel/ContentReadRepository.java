package br.com.radartricolor.persistence.readmodel;

import static br.com.radartricolor.persistence.jooq.Tables.COMMENT;
import static br.com.radartricolor.persistence.jooq.Tables.CONTENT_ITEM;
import static br.com.radartricolor.persistence.jooq.Tables.INFLUENCER;
import static br.com.radartricolor.persistence.jooq.Tables.SOURCE;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.Record;
import org.jooq.SelectField;
import org.jooq.impl.DSL;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Leituras de conteúdo para a API: feed, busca, detalhe, comentários e resumo da home. */
public class ContentReadRepository {

  /** Item resumido, usado nas listas. */
  public record Card(
      long id,
      String type,
      String title,
      String summary,
      String url,
      String imageUrl,
      String author,
      Instant publishedAt,
      String sourceCode,
      String sourceName,
      String influencerSlug,
      String influencerName,
      String storyClusterId) {}

  /** Item completo, usado no detalhe. */
  public record Detail(
      Card card, Instant collectedAt, Map<String, Object> metrics, Map<String, Object> extra) {}

  public record CommentView(
      long id, String author, String text, int likeCount, Instant publishedAt) {}

  /** Filtros comuns de feed e busca; qualquer campo nulo é ignorado. */
  public record Filter(String type, String sourceCode, String influencerSlug) {}

  private static final JsonMapper MAPPER = JsonMapper.builder().findAndAddModules().build();
  private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

  private static final List<SelectField<?>> CARD_FIELDS =
      List.of(
          CONTENT_ITEM.ID,
          CONTENT_ITEM.TYPE,
          CONTENT_ITEM.TITLE,
          CONTENT_ITEM.SUMMARY,
          CONTENT_ITEM.URL,
          CONTENT_ITEM.IMAGE_URL,
          CONTENT_ITEM.AUTHOR,
          CONTENT_ITEM.PUBLISHED_AT,
          SOURCE.CODE,
          SOURCE.NAME,
          INFLUENCER.SLUG,
          INFLUENCER.NAME,
          CONTENT_ITEM.STORY_CLUSTER_ID);

  // A constante gerada é obsoleta (tsvector não tem tipo no jOOQ); referenciamos pelo nome.
  private static final org.jooq.Field<Object> SEARCH_VECTOR =
      DSL.field(DSL.name("content_item", "search_vector"));

  private final DSLContext dsl;

  public ContentReadRepository(DSLContext dsl) {
    this.dsl = dsl;
  }

  /** Feed cronológico (mais recentes primeiro). */
  public Page<Card> feed(Filter filter, int page, int size) {
    Condition where = where(filter);
    long total = count(where);
    List<Card> items =
        baseQuery(where)
            .orderBy(CONTENT_ITEM.PUBLISHED_AT.desc(), CONTENT_ITEM.ID.desc())
            .limit(size)
            .offset(page * size)
            .fetch(ContentReadRepository::card);
    return new Page<>(items, page, size, total);
  }

  /** Busca textual (português, sem acento), ordenada por relevância e depois por data. */
  public Page<Card> search(String query, Filter filter, int page, int size) {
    Condition match =
        DSL.condition(
            "{0} @@ websearch_to_tsquery('portuguese', immutable_unaccent({1}))",
            SEARCH_VECTOR, DSL.val(query));
    Condition where = where(filter).and(match);
    long total = count(where);
    var rank =
        DSL.field(
            "ts_rank({0}, websearch_to_tsquery('portuguese', immutable_unaccent({1})))",
            Double.class, SEARCH_VECTOR, DSL.val(query));
    List<Card> items =
        baseQuery(where)
            .orderBy(rank.desc(), CONTENT_ITEM.PUBLISHED_AT.desc(), CONTENT_ITEM.ID.desc())
            .limit(size)
            .offset(page * size)
            .fetch(ContentReadRepository::card);
    return new Page<>(items, page, size, total);
  }

  public Optional<Detail> findById(long id) {
    return dsl.select(CARD_FIELDS)
        .select(CONTENT_ITEM.COLLECTED_AT, CONTENT_ITEM.METRICS, CONTENT_ITEM.EXTRA)
        .from(CONTENT_ITEM)
        .join(SOURCE)
        .on(SOURCE.ID.eq(CONTENT_ITEM.SOURCE_ID))
        .leftJoin(INFLUENCER)
        .on(INFLUENCER.ID.eq(CONTENT_ITEM.INFLUENCER_ID))
        .where(CONTENT_ITEM.ID.eq(id))
        .fetchOptional(
            r ->
                new Detail(
                    card(r),
                    r.get(CONTENT_ITEM.COLLECTED_AT),
                    map(r.get(CONTENT_ITEM.METRICS)),
                    map(r.get(CONTENT_ITEM.EXTRA))));
  }

  public boolean exists(long id) {
    return dsl.fetchExists(CONTENT_ITEM, CONTENT_ITEM.ID.eq(id));
  }

  /** Comentários mais curtidos de um item. */
  public List<CommentView> comments(long contentId, int limit) {
    return dsl.select(
            COMMENT.ID, COMMENT.AUTHOR, COMMENT.TEXT, COMMENT.LIKE_COUNT, COMMENT.PUBLISHED_AT)
        .from(COMMENT)
        .where(COMMENT.CONTENT_ITEM_ID.eq(contentId))
        .orderBy(COMMENT.LIKE_COUNT.desc(), COMMENT.ID)
        .limit(limit)
        .fetch(r -> new CommentView(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
  }

  /** Os {@code perType} itens mais recentes de cada tipo (NEWS, VIDEO, POST). */
  public Map<String, List<Card>> latestByType(int perType) {
    Map<String, List<Card>> out = new java.util.LinkedHashMap<>();
    for (String type : List.of("NEWS", "VIDEO", "POST")) {
      out.put(
          type,
          baseQuery(CONTENT_ITEM.TYPE.eq(type))
              .orderBy(CONTENT_ITEM.PUBLISHED_AT.desc(), CONTENT_ITEM.ID.desc())
              .limit(perType)
              .fetch(ContentReadRepository::card));
    }
    return out;
  }

  private Condition where(Filter f) {
    Condition c = DSL.trueCondition();
    if (f.type() != null) {
      c = c.and(CONTENT_ITEM.TYPE.eq(f.type()));
    }
    if (f.sourceCode() != null) {
      c = c.and(SOURCE.CODE.eq(f.sourceCode()));
    }
    if (f.influencerSlug() != null) {
      c = c.and(INFLUENCER.SLUG.eq(f.influencerSlug()));
    }
    return c;
  }

  private long count(Condition where) {
    Long n =
        dsl.selectCount()
            .from(CONTENT_ITEM)
            .join(SOURCE)
            .on(SOURCE.ID.eq(CONTENT_ITEM.SOURCE_ID))
            .leftJoin(INFLUENCER)
            .on(INFLUENCER.ID.eq(CONTENT_ITEM.INFLUENCER_ID))
            .where(where)
            .fetchOne(0, Long.class);
    return n == null ? 0 : n;
  }

  private org.jooq.SelectConditionStep<Record> baseQuery(Condition where) {
    return dsl.select(CARD_FIELDS)
        .from(CONTENT_ITEM)
        .join(SOURCE)
        .on(SOURCE.ID.eq(CONTENT_ITEM.SOURCE_ID))
        .leftJoin(INFLUENCER)
        .on(INFLUENCER.ID.eq(CONTENT_ITEM.INFLUENCER_ID))
        .where(where);
  }

  private static Card card(Record r) {
    return new Card(
        r.get(CONTENT_ITEM.ID),
        r.get(CONTENT_ITEM.TYPE),
        r.get(CONTENT_ITEM.TITLE),
        r.get(CONTENT_ITEM.SUMMARY),
        r.get(CONTENT_ITEM.URL),
        r.get(CONTENT_ITEM.IMAGE_URL),
        r.get(CONTENT_ITEM.AUTHOR),
        r.get(CONTENT_ITEM.PUBLISHED_AT),
        r.get(SOURCE.CODE),
        r.get(SOURCE.NAME),
        r.get(INFLUENCER.SLUG),
        r.get(INFLUENCER.NAME),
        r.get(CONTENT_ITEM.STORY_CLUSTER_ID));
  }

  static Map<String, Object> map(JSONB json) {
    return json == null ? Map.of() : MAPPER.readValue(json.data(), MAP);
  }
}
