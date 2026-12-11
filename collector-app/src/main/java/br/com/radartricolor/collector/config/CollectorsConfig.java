package br.com.radartricolor.collector.config;

import br.com.radartricolor.core.collection.port.SourceCollector;
import br.com.radartricolor.integrations.resilience.ResilientSourceCollector;
import br.com.radartricolor.integrations.rss.RssCollector;
import br.com.radartricolor.integrations.rss.RssFeed;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Fontes ativas. Adicionar uma fonte nova é criar o adaptador em integrations e registrar aqui. */
@Configuration(proxyBeanMethods = false)
public class CollectorsConfig {

  @Bean
  RestClient sourcesRestClient(RestClient.Builder builder, CollectorProperties props) {
    HttpClient client =
        HttpClient.newBuilder()
            .connectTimeout(props.http().connectTimeout())
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
    factory.setReadTimeout(props.http().readTimeout());
    return builder
        .requestFactory(factory)
        .defaultHeader(HttpHeaders.USER_AGENT, props.http().userAgent())
        .build();
  }

  @Bean
  List<SourceCollector> sourceCollectors(RestClient sourcesRestClient, CollectorProperties props) {
    var collection = props.collection();
    List<SourceCollector> collectors = new ArrayList<>();
    if (props.sources().rss().enabled()) {
      for (var feed : props.sources().rss().feeds()) {
        collectors.add(
            new ResilientSourceCollector(
                new RssCollector(
                    new RssFeed(feed.source(), feed.url(), feed.trusted()), sourcesRestClient),
                collection.retryAttempts(),
                collection.retryBackoff()));
      }
    }
    return collectors;
  }
}
