package br.com.radartricolor.persistence.content;

import static br.com.radartricolor.persistence.jooq.Tables.KEYWORD;

import br.com.radartricolor.core.content.Keyword;
import br.com.radartricolor.core.content.port.KeywordRepository;
import java.util.List;
import org.jooq.DSLContext;

public class JooqKeywordRepository implements KeywordRepository {

  private final DSLContext dsl;

  public JooqKeywordRepository(DSLContext dsl) {
    this.dsl = dsl;
  }

  @Override
  public List<Keyword> findActive() {
    return dsl.select(KEYWORD.TERM, KEYWORD.POLARITY)
        .from(KEYWORD)
        .where(KEYWORD.ACTIVE.isTrue())
        .orderBy(KEYWORD.ID)
        .fetch(r -> new Keyword(r.value1(), Keyword.Polarity.valueOf(r.value2())));
  }
}
