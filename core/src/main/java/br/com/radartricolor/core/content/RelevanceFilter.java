package br.com.radartricolor.core.content;

import br.com.radartricolor.core.shared.Text;
import java.util.List;

/**
 * Decide se um texto fala do São Paulo FC.
 *
 * <p>Regra do MVP: conta quantos termos INCLUDE distintos e quantos EXCLUDE distintos aparecem no
 * título + resumo (sem acento, sem caixa, palavra inteira). Aceita quando INCLUDE &gt; EXCLUDE.
 * Assim "Prefeitura de São Paulo" (1 a 1) fica fora e "São Paulo FC vence o tricolor gaúcho" (2 a
 * 1) entra.
 */
public final class RelevanceFilter {

  private final List<String> includes;
  private final List<String> excludes;

  public RelevanceFilter(List<Keyword> keywords) {
    this.includes = terms(keywords, Keyword.Polarity.INCLUDE);
    this.excludes = terms(keywords, Keyword.Polarity.EXCLUDE);
  }

  private static List<String> terms(List<Keyword> keywords, Keyword.Polarity polarity) {
    return keywords.stream()
        .filter(k -> k.polarity() == polarity)
        .map(k -> Text.normalize(k.term()))
        .filter(t -> !t.isEmpty())
        .distinct()
        .toList();
  }

  public boolean accept(String title, String summary) {
    String text = " " + Text.normalize(title) + " " + Text.normalize(summary) + " ";
    long in = includes.stream().filter(t -> text.contains(" " + t + " ")).count();
    long out = excludes.stream().filter(t -> text.contains(" " + t + " ")).count();
    return in > out;
  }

  public boolean accept(RawItem item) {
    return item.trusted() || item.influencerId() != null || accept(item.title(), item.summary());
  }
}
