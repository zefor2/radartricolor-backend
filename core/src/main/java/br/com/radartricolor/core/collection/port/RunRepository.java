package br.com.radartricolor.core.collection.port;

import br.com.radartricolor.core.collection.CollectionWindow;
import br.com.radartricolor.core.collection.RunStatus;
import br.com.radartricolor.core.collection.SourceStats;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** Porta de saída: tabela collection_run. */
public interface RunRepository {

  /** Fim da janela da última execução SUCCESS ou PARTIAL. */
  Optional<Instant> lastCompletedWindowEnd();

  /**
   * Grava uma execução RUNNING, de forma atômica, se não houver outra RUNNING iniciada depois de
   * {@code staleBefore}. Devolve vazio quando já existe uma em andamento.
   */
  OptionalLong start(CollectionWindow window, Instant startedAt, Instant staleBefore);

  void finish(
      long runId,
      RunStatus status,
      Instant finishedAt,
      int saved,
      Map<String, SourceStats> sources);
}
