package br.com.radartricolor.collector;

import br.com.radartricolor.core.collection.RunAlreadyInProgressException;
import br.com.radartricolor.core.collection.RunDailyCollection;
import br.com.radartricolor.core.collection.RunResult;
import br.com.radartricolor.core.collection.RunStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Adaptador de entrada: dispara o caso de uso uma vez e traduz o resultado em código de saída. */
@Component
@ConditionalOnProperty(
    name = "radar.collector.run-on-startup",
    havingValue = "true",
    matchIfMissing = true)
public class CollectorRunner implements CommandLineRunner, ExitCodeGenerator {

  private static final Logger LOG = LoggerFactory.getLogger(CollectorRunner.class);

  private final RunDailyCollection runDailyCollection;
  private int exitCode = 0;

  public CollectorRunner(RunDailyCollection runDailyCollection) {
    this.runDailyCollection = runDailyCollection;
  }

  @Override
  public void run(String... args) {
    try {
      RunResult result = runDailyCollection.execute();
      result.sources().forEach((name, s) -> LOG.info("  {} -> {}", name, s));
      exitCode = result.status() == RunStatus.FAILED ? 1 : 0;
    } catch (RunAlreadyInProgressException e) {
      LOG.warn(e.getMessage());
      exitCode = 0; // outra instância já está coletando; repetir não ajuda
    } catch (RuntimeException e) {
      LOG.error("Coleta falhou", e);
      exitCode = 1;
    }
  }

  @Override
  public int getExitCode() {
    return exitCode;
  }
}
