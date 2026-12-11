package br.com.radartricolor.core.content.port;

import br.com.radartricolor.core.content.Keyword;
import java.util.List;

/** Porta de saída: termos ativos do filtro de relevância. */
public interface KeywordRepository {

  List<Keyword> findActive();
}
