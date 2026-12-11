package br.com.radartricolor.core.collection;

/** Estado de uma execução do coletor. */
public enum RunStatus {
  RUNNING,
  /** Todas as fontes responderam. */
  SUCCESS,
  /** Pelo menos uma fonte falhou, mas o que veio das outras foi gravado. */
  PARTIAL,
  /** Nada foi gravado (todas as fontes falharam ou a gravação falhou). */
  FAILED
}
