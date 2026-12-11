package br.com.radartricolor.core.shared;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Normalização de texto em português usada pelo filtro de relevância e pela deduplicação. */
public final class Text {

  private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
  private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

  private Text() {}

  /**
   * Minúsculas, sem acento, só letras e números separados por um espaço. "São Paulo-FC!" vira "sao
   * paulo fc".
   */
  public static String normalize(String input) {
    if (input == null) {
      return "";
    }
    String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
    String noAccents = DIACRITICS.matcher(decomposed).replaceAll("");
    return NON_ALNUM.matcher(noAccents.toLowerCase(Locale.ROOT)).replaceAll(" ").strip();
  }

  /** Remove tags HTML e espaços repetidos de resumos vindos de feeds. */
  public static String stripHtml(String input) {
    if (input == null) {
      return null;
    }
    String text =
        input
            .replaceAll("(?s)<[^>]*>", " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replaceAll("\\s+", " ")
            .strip();
    return text.isEmpty() ? null : text;
  }

  /** Corta o texto no limite, sem quebrar palavra, e acrescenta reticências. */
  public static String truncate(String input, int maxLength) {
    if (input == null || input.length() <= maxLength) {
      return input;
    }
    int cut = input.lastIndexOf(' ', maxLength - 1);
    return input.substring(0, cut > maxLength / 2 ? cut : maxLength - 1).strip() + "…";
  }
}
