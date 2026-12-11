package br.com.radartricolor.core.content;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * URL normalizada para deduplicação: esquema e host em minúsculas, sem fragmento, sem porta padrão,
 * sem barra final e sem parâmetros de rastreamento (utm_*, fbclid, gclid...).
 */
public record CanonicalUrl(String value) {

  private static final Set<String> TRACKING_PARAMS =
      Set.of("fbclid", "gclid", "igshid", "mc_cid", "mc_eid", "ref", "ref_src", "cmpid", "origem");

  public CanonicalUrl {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("URL vazia");
    }
  }

  public static CanonicalUrl of(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("URL vazia");
    }
    URI uri;
    try {
      uri = new URI(raw.strip());
    } catch (URISyntaxException e) {
      throw new IllegalArgumentException("URL inválida: " + raw, e);
    }
    String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
    if (!scheme.equals("http") && !scheme.equals("https")) {
      throw new IllegalArgumentException("URL sem http(s): " + raw);
    }
    String host = uri.getHost();
    if (host == null) {
      throw new IllegalArgumentException("URL sem host: " + raw);
    }
    host = host.toLowerCase(Locale.ROOT);
    if (host.startsWith("www.")) {
      host = host.substring(4);
    }
    int port = uri.getPort();
    boolean defaultPort =
        port == -1
            || (scheme.equals("http") && port == 80)
            || (scheme.equals("https") && port == 443);

    String path = uri.getRawPath() == null ? "" : uri.getRawPath();
    while (path.endsWith("/")) {
      path = path.substring(0, path.length() - 1);
    }

    String query = filterQuery(uri.getRawQuery());

    StringBuilder sb = new StringBuilder("https://").append(host);
    if (!defaultPort) {
      sb.append(':').append(port);
    }
    sb.append(path);
    if (!query.isEmpty()) {
      sb.append('?').append(query);
    }
    return new CanonicalUrl(sb.toString());
  }

  private static String filterQuery(String rawQuery) {
    if (rawQuery == null || rawQuery.isEmpty()) {
      return "";
    }
    return Arrays.stream(rawQuery.split("&"))
        .filter(p -> !p.isEmpty())
        .filter(
            p -> {
              String name = p.split("=", 2)[0].toLowerCase(Locale.ROOT);
              return !name.startsWith("utm_") && !TRACKING_PARAMS.contains(name);
            })
        .sorted()
        .collect(Collectors.joining("&"));
  }

  /** SHA-256 em hexadecimal; é a chave única de content_item. */
  public String hash() {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 indisponível", e);
    }
  }

  @Override
  public String toString() {
    return value;
  }
}
