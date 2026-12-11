package br.com.radartricolor.core.content;

import br.com.radartricolor.core.shared.Text;
import java.time.Instant;
import java.util.Optional;

/** Converte um {@link RawItem} em {@link ContentItem}: URL canônica, texto limpo, data padrão. */
public final class ContentNormalizer {

  private ContentNormalizer() {}

  /** Devolve vazio quando o item não tem URL ou título utilizáveis. */
  public static Optional<ContentItem> normalize(RawItem raw, Instant collectedAt) {
    CanonicalUrl url;
    try {
      url = CanonicalUrl.of(raw.url());
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
    String title = Text.stripHtml(raw.title());
    if (title == null) {
      return Optional.empty();
    }
    String summary = Text.truncate(Text.stripHtml(raw.summary()), ContentItem.MAX_SUMMARY);
    String externalId =
        raw.externalId() == null || raw.externalId().isBlank() ? url.value() : raw.externalId();
    Instant publishedAt = raw.publishedAt() == null ? collectedAt : raw.publishedAt();
    if (publishedAt.isAfter(collectedAt)) {
      publishedAt = collectedAt; // feeds com relógio adiantado não podem furar a ordem do feed
    }
    return Optional.of(
        new ContentItem(
            raw.sourceCode(),
            raw.type(),
            externalId,
            url,
            Text.truncate(title, ContentItem.MAX_TITLE),
            summary,
            blankToNull(raw.author()),
            blankToNull(raw.imageUrl()),
            publishedAt,
            raw.influencerId(),
            null,
            null,
            raw.extra()));
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.strip();
  }
}
