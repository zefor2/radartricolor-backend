package br.com.radartricolor.collector;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Job diário de coleta. Roda uma vez, grava e encerra; quem dispara às 06:00 de America/Sao_Paulo é
 * o agendador da infraestrutura. Código de saída 0 = SUCCESS ou PARTIAL, 1 = FAILED.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CollectorApplication {

  public static void main(String[] args) {
    System.exit(SpringApplication.exit(SpringApplication.run(CollectorApplication.class, args)));
  }
}
