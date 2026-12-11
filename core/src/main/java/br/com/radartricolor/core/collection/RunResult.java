package br.com.radartricolor.core.collection;

import java.util.Map;

/** Resultado de uma execução, devolvido ao CollectorRunner para decidir o código de saída. */
public record RunResult(long runId, RunStatus status, int saved, Map<String, SourceStats> sources) {

  public RunResult {
    sources = Map.copyOf(sources);
  }
}
