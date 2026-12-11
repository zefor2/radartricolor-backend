package br.com.radartricolor.collector.config;

import br.com.radartricolor.core.collection.RunDailyCollection;
import br.com.radartricolor.core.collection.port.SourceCollector;
import br.com.radartricolor.core.content.Deduplicator;
import br.com.radartricolor.persistence.collection.JooqRunRepository;
import br.com.radartricolor.persistence.content.JooqContentRepository;
import br.com.radartricolor.persistence.content.JooqKeywordRepository;
import br.com.radartricolor.persistence.readmodel.MaterializedViewRefresher;
import java.time.Clock;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Monta o caso de uso do core com os adaptadores de persistência e as fontes. */
@Configuration(proxyBeanMethods = false)
public class UseCaseConfig {

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }

  @Bean
  RunDailyCollection runDailyCollection(
      List<SourceCollector> sourceCollectors,
      DSLContext dsl,
      Clock clock,
      CollectorProperties props) {
    var c = props.collection();
    return new RunDailyCollection(
        sourceCollectors,
        new JooqRunRepository(dsl),
        new JooqContentRepository(dsl),
        new JooqKeywordRepository(dsl),
        new MaterializedViewRefresher(
            dsl, props.readModel().views(), props.readModel().refreshTimeoutSeconds()),
        new Deduplicator(c.dedupThreshold()),
        clock,
        new RunDailyCollection.Settings(c.sourceTimeout(), c.initialLookback(), c.maxLookback()));
  }

  /**
   * Em produção o coletor só valida o esquema: se o banco estiver atrás do código, falha rápido.
   */
  @Bean
  FlywayMigrationStrategy flywayMigrationStrategy(CollectorProperties props) {
    return flyway -> {
      if (props.collector().flywayMigrate()) {
        flyway.migrate();
      } else {
        flyway.validate();
      }
    };
  }
}
