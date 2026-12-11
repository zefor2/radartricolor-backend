package br.com.radartricolor.core.content;

import br.com.radartricolor.core.shared.Text;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Remove itens repetidos e agrupa a mesma notícia publicada por veículos diferentes.
 *
 * <ol>
 *   <li>Mesma URL canônica: fica só a primeira ocorrência.
 *   <li>Notícias (NEWS) com títulos parecidos (similaridade de trigramas, como o pg_trgm, acima do
 *       limiar) recebem o mesmo story_cluster_id: a url_hash da notícia mais antiga do grupo.
 * </ol>
 */
public final class Deduplicator {

  private final double similarityThreshold;

  public Deduplicator(double similarityThreshold) {
    if (similarityThreshold <= 0 || similarityThreshold > 1) {
      throw new IllegalArgumentException("limiar deve estar em (0, 1]");
    }
    this.similarityThreshold = similarityThreshold;
  }

  public List<ContentItem> cluster(List<ContentItem> items) {
    Map<String, ContentItem> byHash = new LinkedHashMap<>();
    Set<String> sourceExternal = new HashSet<>();
    for (ContentItem item : items) {
      if (sourceExternal.add(item.sourceCode() + '\u0000' + item.externalId())) {
        byHash.putIfAbsent(item.urlHash(), item);
      }
    }

    List<ContentItem> unique =
        byHash.values().stream()
            .sorted(
                (a, b) -> {
                  int c = a.publishedAt().compareTo(b.publishedAt());
                  return c != 0 ? c : a.urlHash().compareTo(b.urlHash());
                })
            .toList();

    List<Leader> leaders = new ArrayList<>();
    List<ContentItem> result = new ArrayList<>(unique.size());
    for (ContentItem item : unique) {
      if (item.type() != ContentType.NEWS) {
        result.add(item);
        continue;
      }
      Set<String> grams = trigrams(item.title());
      Leader match = null;
      for (Leader leader : leaders) {
        if (similarity(grams, leader.trigrams) >= similarityThreshold) {
          match = leader;
          break;
        }
      }
      if (match == null) {
        match = new Leader(item.urlHash(), grams);
        leaders.add(match);
      }
      result.add(item.withStoryClusterId(match.clusterId));
    }
    return result;
  }

  private record Leader(String clusterId, Set<String> trigrams) {}

  /** Trigramas no estilo pg_trgm: cada palavra com dois espaços antes e um depois. */
  static Set<String> trigrams(String text) {
    Set<String> grams = new HashSet<>();
    for (String word : Text.normalize(text).split(" ")) {
      if (word.isEmpty()) {
        continue;
      }
      String padded = "  " + word + " ";
      for (int i = 0; i + 3 <= padded.length(); i++) {
        grams.add(padded.substring(i, i + 3));
      }
    }
    return grams;
  }

  static double similarity(Set<String> a, Set<String> b) {
    if (a.isEmpty() || b.isEmpty()) {
      return 0;
    }
    int common = 0;
    for (String g : a) {
      if (b.contains(g)) {
        common++;
      }
    }
    return (double) common / (a.size() + b.size() - common);
  }
}
