package br.com.radartricolor.api.content;

import br.com.radartricolor.persistence.readmodel.Page;
import java.util.List;

/** Página de resultados; {@code page} começa em 0. */
public record PageResponse<T>(
    List<T> items, int page, int size, long total, int totalPages, boolean last) {

  public static <T> PageResponse<T> of(Page<T> p) {
    int totalPages = (int) Math.ceil((double) p.total() / p.size());
    return new PageResponse<>(
        p.items(), p.page(), p.size(), p.total(), totalPages, p.page() + 1 >= totalPages);
  }
}
