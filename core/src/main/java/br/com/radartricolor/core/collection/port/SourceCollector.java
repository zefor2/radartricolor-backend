package br.com.radartricolor.core.collection.port;

import br.com.radartricolor.core.collection.CollectionWindow;
import br.com.radartricolor.core.content.RawItem;
import java.util.List;

/**
 * Porta de saída implementada por cada fonte (RSS, Google News, YouTube, Bluesky). Pode lançar
 * exceção: o caso de uso isola a falha e marca a execução como PARTIAL.
 */
public interface SourceCollector {

  /** Nome usado nos logs e em collection_run.stats, por exemplo "rss" ou "youtube". */
  String name();

  List<RawItem> collect(CollectionWindow window) throws Exception;
}
