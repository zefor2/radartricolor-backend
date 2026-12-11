package br.com.radartricolor.core.content;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/** Item normalizado, pronto para ser gravado. */
public record ContentItem(
    String sourceCode,
    ContentType type,
    String externalId,
    CanonicalUrl url,
    String title,
    String summary,
    String author,
    String imageUrl,
    Instant publishedAt,
    Long influencerId,
    String storyClusterId,
    Map<String, Object> metrics,
    Map<String, Object> extra) {

  static final int MAX_TITLE = 500;
  static final int MAX_SUMMARY = 1_000;

  public ContentItem {
    Objects.requireNonNull(sourceCode, "sourceCode");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(externalId, "externalId");
    Objects.requireNonNull(url, "url");
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(publishedAt, "publishedAt");
    metrics = metrics == null ? Map.of() : Map.copyOf(metrics);
    extra = extra == null ? Map.of() : Map.copyOf(extra);
  }

  public String urlHash() {
    return url.hash();
  }

  public ContentItem withStoryClusterId(String clusterId) {
    return new ContentItem(
        sourceCode,
        type,
        externalId,
        url,
        title,
        summary,
        author,
        imageUrl,
        publishedAt,
        influencerId,
        clusterId,
        metrics,
        extra);
  }
}
