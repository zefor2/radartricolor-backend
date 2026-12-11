package br.com.radartricolor.integrations.rss;

import java.util.Objects;

/**
 * Um feed RSS/Atom configurado.
 *
 * @param sourceCode código da fonte na tabela source (ge, uol, gazeta...)
 * @param url endereço do feed
 * @param trusted feed que só publica sobre o SPFC (página do clube no veículo, site oficial): os
 *     itens pulam o filtro de relevância
 */
public record RssFeed(String sourceCode, String url, boolean trusted) {

  public RssFeed {
    Objects.requireNonNull(sourceCode, "sourceCode");
    Objects.requireNonNull(url, "url");
  }
}
