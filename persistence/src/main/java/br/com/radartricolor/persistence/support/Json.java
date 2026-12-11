package br.com.radartricolor.persistence.support;

import java.util.Map;
import org.jooq.JSONB;
import tools.jackson.databind.json.JsonMapper;

/** Conversão de mapas do domínio para jsonb. */
public final class Json {

  private static final JsonMapper MAPPER = JsonMapper.builder().findAndAddModules().build();

  private Json() {}

  public static JSONB jsonb(Object value) {
    if (value == null || (value instanceof Map<?, ?> map && map.isEmpty())) {
      return JSONB.valueOf("{}");
    }
    return JSONB.valueOf(MAPPER.writeValueAsString(value));
  }
}
