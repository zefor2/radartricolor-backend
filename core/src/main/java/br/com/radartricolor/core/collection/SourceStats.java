package br.com.radartricolor.core.collection;

/** Números de uma fonte numa execução; vão para collection_run.stats. */
public record SourceStats(int fetched, int accepted, long durationMillis, String error) {

  public static SourceStats failed(long durationMillis, String error) {
    return new SourceStats(0, 0, durationMillis, error);
  }

  public boolean ok() {
    return error == null;
  }
}
