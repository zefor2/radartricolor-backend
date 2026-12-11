package br.com.radartricolor.collector.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Configuração tipada do coletor (prefixo radar). Uma chave errada derruba o app na subida. */
@Validated
@ConfigurationProperties(prefix = "radar")
public record CollectorProperties(
    @Valid @NotNull Collection collection,
    @Valid @NotNull Http http,
    @Valid @NotNull Sources sources,
    @Valid @NotNull ReadModel readModel,
    @Valid @NotNull Collector collector) {

  public record Collection(
      @NotNull @DefaultValue("5m") Duration sourceTimeout,
      @NotNull @DefaultValue("2d") Duration initialLookback,
      @NotNull @DefaultValue("7d") Duration maxLookback,
      @DecimalMin("0.1") @DecimalMax("1.0") @DefaultValue("0.6") double dedupThreshold,
      @Min(1) @DefaultValue("3") int retryAttempts,
      @NotNull @DefaultValue("2s") Duration retryBackoff) {}

  public record Http(
      @NotNull @DefaultValue("5s") Duration connectTimeout,
      @NotNull @DefaultValue("20s") Duration readTimeout,
      @NotBlank @DefaultValue("RadarTricolor/0.1 (+https://radartricolor.com.br)")
          String userAgent) {}

  public record Sources(@Valid @NotNull Rss rss) {}

  public record Rss(@DefaultValue("true") boolean enabled, @Valid @DefaultValue List<Feed> feeds) {}

  public record Feed(
      @NotBlank String source, @NotBlank String url, @DefaultValue("false") boolean trusted) {}

  /** Views materializadas atualizadas no fim da coleta, na ordem. Vazia até a migração V3. */
  public record ReadModel(
      @DefaultValue List<String> views, @Min(1) @DefaultValue("120") int refreshTimeoutSeconds) {}

  /**
   * @param flywayMigrate true só no perfil local; em produção quem migra é o api-app e o coletor
   *     apenas valida o esquema
   */
  public record Collector(
      @DefaultValue("true") boolean runOnStartup, @DefaultValue("false") boolean flywayMigrate) {}
}
