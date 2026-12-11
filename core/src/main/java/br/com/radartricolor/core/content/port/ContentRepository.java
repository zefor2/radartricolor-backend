package br.com.radartricolor.core.content.port;

import br.com.radartricolor.core.content.ContentItem;
import java.util.List;

/** Porta de saída: gravação idempotente dos itens coletados. */
public interface ContentRepository {

  /** Insere ou atualiza por url_hash. Devolve quantas linhas foram afetadas. */
  int upsertAll(List<ContentItem> items);
}
