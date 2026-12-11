# Radar Tricolor: backend

Hub agregador de notícias, vídeos e posts sobre o São Paulo FC. Este repositório tem dois
executáveis: o **collector-app**, que roda uma vez por dia às 06:00 de Brasília e encerra, e o
**api-app**, que fica ligado servindo o frontend.

Estrutura aprovada em 07/12/2026: Java 21, Spring Boot 4.2, Gradle multi-módulo, arquitetura
hexagonal, jOOQ (sem JPA), Flyway, PostgreSQL 16, sem Spring Batch.

## Módulos

| Módulo | O que tem | Depende de |
|---|---|---|
| `core` | Domínio e casos de uso, Java puro (`CanonicalUrl`, `RelevanceFilter`, `Deduplicator`, `RunDailyCollection`) e as portas | nada |
| `persistence` | Migrações Flyway, código jOOQ gerado, repositórios de escrita e leitura | core |
| `integrations` | Adaptadores das fontes (`RssCollector`) e o decorator de retry | core |
| `collector-app` | App Spring Boot sem web: `CollectorRunner` executa a coleta e sai | core, persistence, integrations |
| `api-app` | App Spring Boot web: migra o banco na subida e serve `/api/v1/**` | core, persistence |

Regras checadas por ArchUnit: o `core` não importa Spring, jOOQ, Jackson nem bibliotecas de fonte;
a API não depende de `integrations`.

## Rodar localmente

Pré-requisitos: JDK 21 e Docker.

```bash
./gradlew build                      # compila, gera o jOOQ (Testcontainers) e roda todos os testes
./gradlew :api-app:bootRun           # sobe o PostgreSQL do compose.yaml, migra e serve em :8080
./gradlew :collector-app:bootRun     # executa uma coleta e encerra
curl localhost:8080/api/v1/status
```

Sem Docker, aponte a geração do jOOQ e os testes para um PostgreSQL 16 existente (o esquema
`public` desses bancos é apagado e recriado):

```bash
export JOOQ_CODEGEN_JDBC_URL=jdbc:postgresql://localhost:5432/radar_codegen JOOQ_CODEGEN_USER=radar JOOQ_CODEGEN_PASSWORD=radar
export RADAR_TEST_JDBC_URL=jdbc:postgresql://localhost:5432/radar_test RADAR_TEST_DB_USER=radar RADAR_TEST_DB_PASSWORD=radar
./gradlew build
```

## Rodar tudo em containers

O `compose.yaml` sobe o PostgreSQL (com healthcheck) e, por perfis, a API e o coletor. A imagem
(`Dockerfile`) só empacota o jar, porque a geração do jOOQ precisa de Docker durante o build:

```bash
./gradlew :api-app:bootJar :collector-app:bootJar
docker compose up -d                                       # só o PostgreSQL (localhost:5432)
docker compose --profile api up -d --build --wait          # PostgreSQL + API em localhost:8080
docker compose --profile collector run --rm --build collector   # uma coleta e encerra (sobe a API antes, que migra o banco)
docker compose --profile api --profile collector down      # desliga (acrescente -v para apagar os dados)
```

## Coleta (collector-app)

`RunDailyCollection.execute()`:

1. Abre a execução em `collection_run` (advisory lock: duas coletas simultâneas não passam; uma
   RUNNING com mais de 1 hora é dada como morta e vira FAILED).
2. Janela = do fim da última coleta SUCCESS/PARTIAL até agora (2 dias na primeira, no máximo 7).
3. Roda cada fonte numa virtual thread com timeout; cada feed RSS é uma fonte separada, com retry
   e backoff exponencial (Resilience4j).
4. Filtra relevância (palavras da tabela `keyword`; feeds `trusted` pulam o filtro), normaliza a
   URL, deduplica por `url_hash` e agrupa a mesma notícia de veículos diferentes por trigramas.
5. Grava com `INSERT ... ON CONFLICT (url_hash) DO UPDATE` em lotes de 500 (idempotente).
6. Atualiza as views materializadas (lista vazia até a V3) e fecha a execução com as
   estatísticas por fonte em `stats` (jsonb).

Código de saída: 0 para SUCCESS ou PARTIAL, 1 para FAILED. Em produção o coletor só **valida** o
esquema (quem migra é a API); no perfil `local` ele também migra.

## Feeds

Configurados em `collector-app/src/main/resources/application.yml` (`radar.sources.rss.feeds`).
**Os endereços ainda não foram verificados** (o ambiente onde o código foi escrito não alcança
esses sites). Antes de ir para produção, rode `./gradlew :collector-app:bootRun` e confira em
`collection_run.stats` quais feeds responderam; troque ou remova os que falharem. Veículos sem RSS
entram pelo coletor do Google News (próxima etapa).

## Banco

- `V1__schema.sql`: `source`, `influencer`, `content_item` (com `search_vector` gerado em
  português sem acento), `comment`, `keyword`, `collection_run`, `notification_log`; extensões
  `unaccent` e `pg_trgm`.
- `V2__seed_sources_and_keywords.sql`: fontes e palavras-chave iniciais. Nomes do elenco entram
  pelo admin.
- Próxima: `V3__read_views.sql` com `mv_feed` e `mv_home_summary`.

Uma migração publicada nunca é editada; mudança de formato ganha uma nova versão.
