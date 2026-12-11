package br.com.radartricolor.core.collection;

import java.time.Instant;
import java.util.Objects;

/** Intervalo coberto por uma execução: do fim da última coleta com sucesso até agora. */
public record CollectionWindow(Instant from, Instant to) {

  public CollectionWindow {
    Objects.requireNonNull(from, "from");
    Objects.requireNonNull(to, "to");
    if (from.isAfter(to)) {
      throw new IllegalArgumentException("janela invertida: " + from + " > " + to);
    }
  }

  public boolean contains(Instant instant) {
    return !instant.isBefore(from) && !instant.isAfter(to);
  }
}
