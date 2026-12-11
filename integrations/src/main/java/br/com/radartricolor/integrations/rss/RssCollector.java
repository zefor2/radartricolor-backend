package br.com.radartricolor.integrations.rss;

import br.com.radartricolor.core.collection.CollectionWindow;
import br.com.radartricolor.core.collection.port.SourceCollector;
import br.com.radartricolor.core.content.ContentType;
import br.com.radartricolor.core.content.RawItem;
import com.rometools.rome.feed.synd.SyndContent;
import com.rometools.rome.feed.synd.SyndEnclosure;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jdom2.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Lê um feed RSS/Atom com o Rome e converte cada entrada em {@link RawItem}. Tipos do Rome nunca
 * saem desta classe. Uma instância por feed, para que a falha de um veículo não afete os outros.
 */
public class RssCollector implements SourceCollector {

  private static final Logger LOG = LoggerFactory.getLogger(RssCollector.class);
  private static final Pattern IMG_SRC =
      Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

  private final RssFeed feed;
  private final RestClient http;

  public RssCollector(RssFeed feed, RestClient http) {
    this.feed = feed;
    this.http = http;
  }

  @Override
  public String name() {
    return "rss:" + feed.sourceCode();
  }

  @Override
  public List<RawItem> collect(CollectionWindow window) throws Exception {
    byte[] body =
        http.get()
            .uri(feed.url())
            .accept(
                MediaType.parseMediaType("application/rss+xml"),
                MediaType.parseMediaType("application/atom+xml"),
                MediaType.APPLICATION_XML,
                MediaType.TEXT_XML,
                MediaType.ALL)
            .retrieve()
            .body(byte[].class);
    if (body == null || body.length == 0) {
      return List.of();
    }
    SyndFeed parsed = parse(body);
    List<RawItem> items = new ArrayList<>();
    for (SyndEntry entry : parsed.getEntries()) {
      toRawItem(entry).ifPresent(items::add);
    }
    LOG.info("Feed {} ({}): {} entradas", feed.sourceCode(), feed.url(), items.size());
    return items;
  }

  private static SyndFeed parse(byte[] body) throws Exception {
    try (XmlReader reader = new XmlReader(new ByteArrayInputStream(body))) {
      SyndFeedInput input = new SyndFeedInput();
      input.setAllowDoctypes(false); // sem DTD externo (XXE)
      return input.build(reader);
    } catch (IOException e) {
      throw new IOException("Feed ilegível: " + e.getMessage(), e);
    }
  }

  Optional<RawItem> toRawItem(SyndEntry entry) {
    String link = entry.getLink();
    if (link == null || link.isBlank()) {
      link = entry.getUri();
    }
    if (link == null || link.isBlank() || entry.getTitle() == null) {
      return Optional.empty();
    }
    String summary = summaryOf(entry);
    return Optional.of(
        new RawItem(
            feed.sourceCode(),
            ContentType.NEWS,
            entry.getUri() == null || entry.getUri().isBlank() ? link : entry.getUri(),
            link.strip(),
            entry.getTitle(),
            summary,
            entry.getAuthor(),
            imageOf(entry, summary).orElse(null),
            toInstant(
                entry.getPublishedDate() != null
                    ? entry.getPublishedDate()
                    : entry.getUpdatedDate()),
            feed.trusted(),
            null,
            Map.of("feed", feed.url())));
  }

  private static String summaryOf(SyndEntry entry) {
    SyndContent description = entry.getDescription();
    if (description != null && description.getValue() != null) {
      return description.getValue();
    }
    return entry.getContents().stream()
        .map(SyndContent::getValue)
        .filter(v -> v != null)
        .findFirst()
        .orElse(null);
  }

  /** Imagem do enclosure, de media:content/media:thumbnail ou da primeira &lt;img&gt; do resumo. */
  private static Optional<String> imageOf(SyndEntry entry, String summaryHtml) {
    for (SyndEnclosure enclosure : entry.getEnclosures()) {
      if (enclosure.getType() != null && enclosure.getType().startsWith("image/")) {
        return Optional.ofNullable(enclosure.getUrl());
      }
    }
    for (Element element : entry.getForeignMarkup()) {
      String name = element.getName();
      if ((name.equals("content") || name.equals("thumbnail"))
          && element.getAttributeValue("url") != null) {
        return Optional.of(element.getAttributeValue("url"));
      }
    }
    if (summaryHtml != null) {
      Matcher m = IMG_SRC.matcher(summaryHtml);
      if (m.find()) {
        return Optional.of(m.group(1));
      }
    }
    return Optional.empty();
  }

  private static Instant toInstant(Date date) {
    return date == null ? null : date.toInstant();
  }
}
