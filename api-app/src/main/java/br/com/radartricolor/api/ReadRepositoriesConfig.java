package br.com.radartricolor.api;

import br.com.radartricolor.persistence.readmodel.CatalogReadRepository;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository;
import br.com.radartricolor.persistence.readmodel.StatusReadRepository;
import org.jooq.DSLContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ReadRepositoriesConfig {

  @Bean
  StatusReadRepository statusReadRepository(DSLContext dsl) {
    return new StatusReadRepository(dsl);
  }

  @Bean
  ContentReadRepository contentReadRepository(DSLContext dsl) {
    return new ContentReadRepository(dsl);
  }

  @Bean
  CatalogReadRepository catalogReadRepository(DSLContext dsl) {
    return new CatalogReadRepository(dsl);
  }
}
