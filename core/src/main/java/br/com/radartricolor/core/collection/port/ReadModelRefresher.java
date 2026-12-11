package br.com.radartricolor.core.collection.port;

/** Porta de saída: atualiza as views materializadas lidas pela API. */
public interface ReadModelRefresher {

  void refreshAll();
}
