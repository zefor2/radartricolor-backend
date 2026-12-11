# Requisições da API (curl)

No Postman: **Import → Raw text** (um comando por vez) ou **Import → Link** com
`http://localhost:8080/v3/api-docs` para importar tudo. Swagger UI: `http://localhost:8080/swagger-ui.html`.
Paginação: `page` começa em 0, `size` vai de 1 a 50. Erros seguem RFC 7807 (`detail`, `status`, `title`).

```bash
curl --location 'http://localhost:8080/api/v1/status'
curl --location 'http://localhost:8080/api/v1/home?perType=5'
curl --location 'http://localhost:8080/api/v1/feed?page=0&size=20'
curl --location 'http://localhost:8080/api/v1/feed?type=NEWS&source=ge&size=10'
curl --location 'http://localhost:8080/api/v1/search?q=sao%20paulo&page=0&size=20'
curl --location 'http://localhost:8080/api/v1/feed?onlyInfluencers=true'
curl --location 'http://localhost:8080/api/v1/comments/top?limit=5'
curl --location 'http://localhost:8080/api/v1/content/1'
curl --location 'http://localhost:8080/api/v1/content/1/comments?limit=20'
curl --location 'http://localhost:8080/api/v1/sources'
curl --location 'http://localhost:8080/api/v1/influencers'
curl --location 'http://localhost:8080/api/v1/influencers/{slug}'
curl --location 'http://localhost:8080/api/v1/influencers/{slug}/content?page=0&size=20'
curl --location 'http://localhost:8080/actuator/health'
curl --location 'http://localhost:8080/actuator/info'
```
