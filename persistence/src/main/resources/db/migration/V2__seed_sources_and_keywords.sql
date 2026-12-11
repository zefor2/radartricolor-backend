-- Fontes iniciais. Os endereços de feed ficam no application.yml (radar.sources.rss.feeds).
INSERT INTO source (code, name, kind, base_url) VALUES
    ('ge',          'ge',                 'RSS', 'https://ge.globo.com'),
    ('uol',         'UOL Esporte',        'RSS', 'https://www.uol.com.br/esporte'),
    ('espn',        'ESPN',               'RSS', 'https://www.espn.com.br'),
    ('gazeta',      'Gazeta Esportiva',   'RSS', 'https://www.gazetaesportiva.com'),
    ('lance',       'Lance!',             'RSS', 'https://www.lance.com.br'),
    ('spfc',        'Site oficial SPFC',  'RSS', 'https://www.saopaulofc.net'),
    ('google-news', 'Google News',        'RSS', 'https://news.google.com'),
    ('youtube',     'YouTube',            'API', 'https://www.youtube.com'),
    ('bluesky',     'Bluesky',            'API', 'https://bsky.app');

-- Filtro de relevância: um texto entra quando casa mais termos INCLUDE do que EXCLUDE.
-- Nomes do elenco (categoria JOGADOR) entram pelo admin, porque mudam a cada janela.
INSERT INTO keyword (term, polarity, category) VALUES
    ('São Paulo FC',             'INCLUDE', 'CLUBE'),
    ('São Paulo Futebol Clube',  'INCLUDE', 'CLUBE'),
    ('SPFC',                     'INCLUDE', 'CLUBE'),
    ('Tricolor paulista',        'INCLUDE', 'CLUBE'),
    ('Tricolor do Morumbi',      'INCLUDE', 'CLUBE'),
    ('Soberano',                 'INCLUDE', 'CLUBE'),
    ('Morumbis',                 'INCLUDE', 'ESTADIO'),
    ('Morumbi',                  'INCLUDE', 'ESTADIO'),
    ('CT da Barra Funda',        'INCLUDE', 'CONTEXTO'),
    ('São Paulo',                'INCLUDE', 'CLUBE'),
    ('Prefeitura de São Paulo',  'EXCLUDE', 'CONTEXTO'),
    ('Governo de São Paulo',     'EXCLUDE', 'CONTEXTO'),
    ('Estado de São Paulo',      'EXCLUDE', 'CONTEXTO'),
    ('Câmara de São Paulo',      'EXCLUDE', 'CONTEXTO'),
    ('Bolsa de São Paulo',       'EXCLUDE', 'CONTEXTO'),
    ('Metrô de São Paulo',       'EXCLUDE', 'CONTEXTO'),
    ('Tricolor gaúcho',          'EXCLUDE', 'CONTEXTO'),
    ('Tricolor carioca',         'EXCLUDE', 'CONTEXTO'),
    ('Tricolor baiano',          'EXCLUDE', 'CONTEXTO'),
    ('Tricolor de Aço',          'EXCLUDE', 'CONTEXTO');
