-- Radar Tricolor: esquema inicial (MVP).
-- Datas em timestamptz (UTC); a conversão para o horário de Brasília acontece só no frontend.

CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- unaccent() não é IMMUTABLE, o que impede usá-la em coluna gerada e índice.
-- Este wrapper fixa o dicionário e pode ser marcado como IMMUTABLE com segurança.
CREATE FUNCTION immutable_unaccent(text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
    RETURN unaccent('unaccent'::regdictionary, $1);

-- Fontes: veículos (RSS), APIs (YouTube, Bluesky) e o Google News.
CREATE TABLE source (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code        text        NOT NULL UNIQUE,
    name        text        NOT NULL,
    kind        text        NOT NULL CHECK (kind IN ('RSS', 'API')),
    base_url    text,
    enabled     boolean     NOT NULL DEFAULT true,
    config      jsonb       NOT NULL DEFAULT '{}'::jsonb,
    created_at  timestamptz NOT NULL DEFAULT now()
);

-- Influenciadores curados (só canais do YouTube no MVP; Bluesky e RSS ficam prontos no esquema).
CREATE TABLE influencer (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name                text        NOT NULL,
    slug                text        NOT NULL UNIQUE,
    bio                 text,
    avatar_url          text,
    youtube_channel_id  text UNIQUE,
    bluesky_handle      text UNIQUE,
    rss_url             text,
    links               jsonb       NOT NULL DEFAULT '{}'::jsonb,
    active              boolean     NOT NULL DEFAULT true,
    created_at          timestamptz NOT NULL DEFAULT now()
);

-- Notícia, vídeo e post numa tabela só; campos específicos de cada tipo ficam em extra/metrics.
CREATE TABLE content_item (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type              text        NOT NULL CHECK (type IN ('NEWS', 'VIDEO', 'POST')),
    source_id         bigint      NOT NULL REFERENCES source (id),
    influencer_id     bigint REFERENCES influencer (id),
    external_id       text        NOT NULL,
    url               text        NOT NULL,
    url_hash          text        NOT NULL,
    title             text        NOT NULL,
    summary           text,
    author            text,
    image_url         text,
    published_at      timestamptz NOT NULL,
    collected_at      timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    story_cluster_id  text,
    metrics           jsonb       NOT NULL DEFAULT '{}'::jsonb,
    extra             jsonb       NOT NULL DEFAULT '{}'::jsonb,
    search_vector     tsvector GENERATED ALWAYS AS (
        setweight(to_tsvector('portuguese', immutable_unaccent(coalesce(title, ''))), 'A') ||
        setweight(to_tsvector('portuguese', immutable_unaccent(coalesce(summary, ''))), 'B')
    ) STORED,
    CONSTRAINT content_item_url_hash_uk UNIQUE (url_hash),
    CONSTRAINT content_item_source_external_uk UNIQUE (source_id, external_id)
);

CREATE INDEX content_item_published_idx ON content_item (published_at DESC, id DESC);
CREATE INDEX content_item_type_published_idx ON content_item (type, published_at DESC, id DESC);
CREATE INDEX content_item_influencer_idx ON content_item (influencer_id, published_at DESC) WHERE influencer_id IS NOT NULL;
CREATE INDEX content_item_cluster_idx ON content_item (story_cluster_id) WHERE story_cluster_id IS NOT NULL;
CREATE INDEX content_item_search_idx ON content_item USING gin (search_vector);
CREATE INDEX content_item_title_trgm_idx ON content_item USING gin (immutable_unaccent(lower(title)) gin_trgm_ops);

-- Comentários (top comentários dos vídeos do YouTube).
CREATE TABLE comment (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    content_item_id  bigint      NOT NULL REFERENCES content_item (id) ON DELETE CASCADE,
    external_id      text        NOT NULL,
    author           text,
    text             text        NOT NULL,
    like_count       integer     NOT NULL DEFAULT 0,
    published_at     timestamptz NOT NULL,
    collected_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT comment_item_external_uk UNIQUE (content_item_id, external_id)
);

CREATE INDEX comment_item_likes_idx ON comment (content_item_id, like_count DESC);

-- Palavras-chave do filtro de relevância (editáveis pelo admin).
CREATE TABLE keyword (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    term       text NOT NULL UNIQUE,
    polarity   text NOT NULL CHECK (polarity IN ('INCLUDE', 'EXCLUDE')),
    category   text NOT NULL CHECK (category IN ('CLUBE', 'JOGADOR', 'ESTADIO', 'CONTEXTO')),
    active     boolean NOT NULL DEFAULT true
);

-- Uma linha por execução do coletor.
CREATE TABLE collection_run (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    started_at   timestamptz NOT NULL,
    finished_at  timestamptz,
    status       text        NOT NULL CHECK (status IN ('RUNNING', 'SUCCESS', 'PARTIAL', 'FAILED')),
    window_from  timestamptz NOT NULL,
    window_to    timestamptz NOT NULL,
    stats        jsonb       NOT NULL DEFAULT '{}'::jsonb
);

CREATE INDEX collection_run_started_idx ON collection_run (started_at DESC);

-- Garante o resumo diário uma vez por execução, canal e destinatário.
CREATE TABLE notification_log (
    id                   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    run_id               bigint      NOT NULL REFERENCES collection_run (id),
    channel              text        NOT NULL,
    recipient            text        NOT NULL,
    status               text        NOT NULL,
    provider_message_id  text,
    error                text,
    sent_at              timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT notification_log_uk UNIQUE (run_id, channel, recipient)
);
