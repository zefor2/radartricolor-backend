package br.com.radartricolor.core.content;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * Item como veio da fonte, já convertido para tipos do domínio pelo adaptador.
 *
 * @param sourceCode código da fonte (tabela source), por exemplo "ge"
 * @param externalId identificador estável na fonte (guid do RSS, id do vídeo)
 * @param trusted fonte que só publica sobre o SPFC (feed do clube, canal curado): pula o filtro de
 *     relevância
 * @param influencerId influenciador curado dono do conteúdo, ou null
 */
public record RawItem(
    String sourceCode,
    ContentType type,
    String externalId,
    String url,
    String title,
    String summary,
    String author,
    String imageUrl,
    Instant publishedAt,
    boolean trusted,
    Long influencerId,
    Map<String, Object> extra) {

  public RawItem {
    Objects.requireNonNull(sourceCode, "sourceCode");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(url, "url");
    Objects.requireNonNull(title, "title");
    extra = extra == null ? Map.of() : Map.copyOf(extra);
  }
}
