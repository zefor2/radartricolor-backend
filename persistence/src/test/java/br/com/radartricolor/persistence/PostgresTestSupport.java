package br.com.radartricolor.persistence;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.flywaydb.core.Flyway;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL 16 real para os testes de persistência: Testcontainers por padrão, ou o banco de
 * RADAR_TEST_JDBC_URL quando definido (útil sem Docker). O esquema é recriado pelo Flyway.
 */
public abstract class PostgresTestSupport {

  private static PostgreSQLContainer container;
  protected static DSLContext dsl;

  @BeforeAll
  static void startDatabase() {
    if (dsl != null) {
      return;
    }
    String url = System.getenv("RADAR_TEST_JDBC_URL");
    String user = System.getenv().getOrDefault("RADAR_TEST_DB_USER", "postgres");
    String password = System.getenv().getOrDefault("RADAR_TEST_DB_PASSWORD", "");
    if (url == null) {
      assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker indisponível");
      container = new PostgreSQLContainer("postgres:16-alpine");
      container.start();
      url = container.getJdbcUrl();
      user = container.getUsername();
      password = container.getPassword();
    }
    PGSimpleDataSource ds = new PGSimpleDataSource();
    ds.setUrl(url);
    ds.setUser(user);
    ds.setPassword(password);
    Flyway flyway =
        Flyway.configure()
            .dataSource(ds)
            .locations("classpath:db/migration")
            .cleanDisabled(false)
            .load();
    flyway.clean();
    flyway.migrate();
    dsl = DSL.using(ds, SQLDialect.POSTGRES);
  }

  @BeforeEach
  void cleanData() {
    dsl.execute(
        "TRUNCATE content_item, comment, collection_run, notification_log RESTART IDENTITY CASCADE");
  }
}
