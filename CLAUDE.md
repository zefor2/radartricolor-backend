# Radar Tricolor: backend

Hub agregador de notícias, vídeos e posts sobre o São Paulo FC. Dois executáveis: `collector-app`
(roda uma vez por dia às 06:00 de Brasília e encerra) e `api-app` (fica ligado servindo o
frontend). Detalhes de negócio e da coleta estão no [README.md](README.md).

Stack: Java 21, Spring Boot 4.2, Gradle multi-módulo (Kotlin DSL), arquitetura hexagonal, jOOQ
(sem JPA), Flyway, PostgreSQL 16, Resilience4j. Sem Spring Batch.

## Módulos e dependências

- `core`: domínio, casos de uso e portas. Java puro.
- `persistence`: migrações Flyway, código jOOQ gerado, repositórios. Depende de `core`.
- `integrations`: adaptadores das fontes (RSS) e retry. Depende de `core`.
- `collector-app`: Spring Boot sem web. Depende de `core`, `persistence`, `integrations`.
- `api-app`: Spring Boot web. Depende de `core` e `persistence`, **nunca** de `integrations`.
- `build-logic`: plugins de convenção (`radar.java-conventions`, `radar.jooq-codegen`,
  `radar.spring-boot-app`).

Regras checadas por ArchUnit (não as quebre, o build falha): o `core` não importa Spring, jOOQ,
Jackson nem bibliotecas de fonte; a API não depende de `integrations`.

## Comandos

Use JDK 21 (o Gradle exige 17+; confira `JAVA_HOME`). O build precisa de Docker, porque a geração
do jOOQ sobe um PostgreSQL via Testcontainers.

```bash
./gradlew build                     # compila, gera jOOQ, spotless e todos os testes
./gradlew spotlessApply             # formata (google-java-format)
./gradlew :api-app:bootRun          # perfil local; sobe o PostgreSQL do compose.yaml
./gradlew :collector-app:bootRun    # uma coleta e encerra
./gradlew :core:test                # testes de um módulo
./gradlew :api-app:bootJar :collector-app:bootJar   # jars para as imagens Docker
docker compose --profile api up -d --build --wait   # PostgreSQL + API em containers
docker compose --profile collector run --rm --build collector
```

Sem Docker, aponte `JOOQ_CODEGEN_JDBC_URL/USER/PASSWORD` e `RADAR_TEST_JDBC_URL/DB_USER/DB_PASSWORD`
para um PostgreSQL 16 (o esquema `public` é apagado e recriado). Ver README.

## Convenções

- Compilação com `-Xlint:all -Werror`: warnings quebram o build.
- Formatação por Spotless/google-java-format; rode `spotlessApply` antes de commitar.
- Código jOOQ é gerado em `persistence/build/generated-src`; nunca edite nem versione.
- Migrações em `persistence/src/main/resources/db/migration`. **Migração publicada nunca é
  editada**: mudança de formato vira uma nova versão (`V3__...`).
- A API é dona das migrações em produção; o coletor só valida o esquema (no perfil `local` ele
  também migra).
- Coletor: código de saída 0 para SUCCESS/PARTIAL, 1 para FAILED. Gravação idempotente
  (`ON CONFLICT (url_hash)`).
- Feeds RSS em `collector-app/src/main/resources/application.yml` ainda não foram todos
  verificados (o do Lance retorna 404).
- Código e comentários em português; identificadores seguem o padrão já existente.

## API de leitura

Controllers em `api-app` (`content/`, `catalog/`, `status/`) leem via repositórios de
`persistence/readmodel` (`ContentReadRepository`, `CatalogReadRepository`, `StatusReadRepository`),
registrados em `ReadRepositoriesConfig`. Swagger UI em `/swagger-ui.html` (springdoc); documente
novos endpoints com `@Tag`/`@Operation`/`@Parameter`. A busca usa `search_vector` referenciado por
nome (a constante gerada pelo jOOQ é deprecated e `-Werror` quebraria). Erros de validação são
`ResponseStatusException` (RFC 7807). Lista de curls em [docs/curls.md](docs/curls.md).

## Docker

`compose.yaml` sobe o PostgreSQL (healthcheck) e, por perfis `api`/`collector`, os apps. O
`Dockerfile` só empacota o jar (`--build-arg MODULE=api-app|collector-app`), pois o jOOQ não gera
dentro de `docker build`. Neste computador há variáveis `DOCKER_HOST` do antigo Docker Toolbox que
apontam para uma VM inexistente: use `unset DOCKER_HOST DOCKER_TLS_VERIFY DOCKER_CERT_PATH
DOCKER_MACHINE_NAME` e `DOCKER_CONTEXT=desktop-linux`.

## CI

`.github/workflows/ci.yml` roda `./gradlew build --no-daemon` em PRs e no `main`.
