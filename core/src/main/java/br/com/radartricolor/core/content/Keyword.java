package br.com.radartricolor.core.content;

/** Termo do filtro de relevância. */
public record Keyword(String term, Polarity polarity) {

  public enum Polarity {
    INCLUDE,
    EXCLUDE
  }
}
