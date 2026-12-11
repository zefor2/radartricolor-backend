package br.com.radartricolor.integrations.resilience;

import br.com.radartricolor.core.collection.CollectionWindow;
import br.com.radartricolor.core.collection.port.SourceCollector;
import br.com.radartricolor.core.content.RawItem;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import java.util.List;

/**
 * Decorator com retry e backoff exponencial (Resilience4j) para qualquer fonte. Como o coletor roda
 * uma vez por dia e encerra, circuit breaker não ajuda aqui; ele entra quando houver chamadas
 * repetidas à mesma fonte na mesma execução (paginação do YouTube).
 */
public class ResilientSourceCollector implements SourceCollector {

  private final SourceCollector delegate;
  private final Retry retry;

  public ResilientSourceCollector(
      SourceCollector delegate, int maxAttempts, Duration initialBackoff) {
    this.delegate = delegate;
    this.retry =
        Retry.of(
            delegate.name(),
            RetryConfig.custom()
                .maxAttempts(maxAttempts)
                .intervalFunction(IntervalFunction.ofExponentialBackoff(initialBackoff, 2.0))
                .retryExceptions(Exception.class)
                .ignoreExceptions(InterruptedException.class)
                .build());
  }

  @Override
  public String name() {
    return delegate.name();
  }

  @Override
  public List<RawItem> collect(CollectionWindow window) throws Exception {
    return retry.executeCallable(() -> delegate.collect(window));
  }
}
