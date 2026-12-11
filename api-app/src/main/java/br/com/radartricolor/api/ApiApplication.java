package br.com.radartricolor.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API síncrona que serve o frontend. Só lê do PostgreSQL (views materializadas) e é quem aplica as
 * migrações Flyway na subida. Nunca chama fontes externas.
 */
@SpringBootApplication
public class ApiApplication {

  public static void main(String[] args) {
    SpringApplication.run(ApiApplication.class, args);
  }
}
