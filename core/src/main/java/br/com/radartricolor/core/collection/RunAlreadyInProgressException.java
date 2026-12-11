package br.com.radartricolor.core.collection;

/** Já existe uma execução RUNNING recente; esta é abortada para não coletar em dobro. */
public class RunAlreadyInProgressException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public RunAlreadyInProgressException() {
    super("Já existe uma coleta em andamento iniciada há menos de 1 hora");
  }
}
