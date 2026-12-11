package br.com.radartricolor.api.content;

import br.com.radartricolor.persistence.readmodel.ContentReadRepository;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.Card;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.CommentView;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.Detail;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.Filter;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.Headline;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.Last24h;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.TopComment;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Endpoints de leitura de conteúdo: home, feed, busca, detalhe e comentários. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Conteúdo", description = "Notícias, vídeos e posts coletados")
public class ContentController {

  static final Set<String> TYPES = Set.of("NEWS", "VIDEO", "POST");
  static final int MAX_SIZE = 50;

  private final ContentReadRepository repository;

  public ContentController(ContentReadRepository repository) {
    this.repository = repository;
  }

  /** Resposta de GET /api/v1/home. */
  public record HomeResponse(Headline headline, Last24h last24h, Map<String, List<Card>> latest) {}

  @Operation(
      summary = "Resumo da home",
      description =
          "Destaque do dia, contagens das últimas 24 h e os itens mais recentes de cada tipo.")
  @GetMapping("/home")
  public HomeResponse home(
      @Parameter(description = "Itens por tipo em `latest` (1 a 20)")
          @RequestParam(defaultValue = "5")
          int perType) {
    if (perType < 1 || perType > 20) {
      throw bad("perType deve estar entre 1 e 20");
    }
    return new HomeResponse(
        repository.headline().orElse(null), repository.last24h(), repository.latestByType(perType));
  }

  @Operation(
      summary = "Comentários em destaque",
      description = "Os mais curtidos do site, com o lugar onde foram feitos.")
  @GetMapping("/comments/top")
  public List<TopComment> topComments(
      @Parameter(description = "Máximo de comentários (1 a 50)") @RequestParam(defaultValue = "5")
          int limit) {
    if (limit < 1 || limit > 50) {
      throw bad("limit deve estar entre 1 e 50");
    }
    return repository.topComments(limit);
  }

  @Operation(
      summary = "Feed cronológico",
      description = "Mais recentes primeiro. Todos os filtros são opcionais.")
  @GetMapping("/feed")
  public PageResponse<Card> feed(
      @Parameter(description = "NEWS, VIDEO ou POST") @RequestParam(required = false) String type,
      @Parameter(description = "Código da fonte, ex.: ge, gazeta, youtube")
          @RequestParam(required = false)
          String source,
      @Parameter(description = "Slug do influenciador") @RequestParam(required = false)
          String influencer,
      @Parameter(description = "true = só itens de influenciadores (de qualquer tipo)")
          @RequestParam(defaultValue = "false")
          boolean onlyInfluencers,
      @Parameter(description = "Página, começando em 0") @RequestParam(defaultValue = "0") int page,
      @Parameter(description = "Itens por página (1 a 50)") @RequestParam(defaultValue = "20")
          int size) {
    checkPaging(page, size);
    return PageResponse.of(
        repository.feed(filter(type, source, influencer, onlyInfluencers), page, size));
  }

  @Operation(
      summary = "Busca textual",
      description = "Texto em português, sem diferenciar acento. Ordena por relevância.")
  @GetMapping("/search")
  public PageResponse<Card> search(
      @Parameter(description = "Termo de busca (mínimo 2 caracteres)", example = "Calleri")
          @RequestParam
          String q,
      @Parameter(description = "NEWS, VIDEO ou POST") @RequestParam(required = false) String type,
      @Parameter(description = "Código da fonte") @RequestParam(required = false) String source,
      @Parameter(description = "Página, começando em 0") @RequestParam(defaultValue = "0") int page,
      @Parameter(description = "Itens por página (1 a 50)") @RequestParam(defaultValue = "20")
          int size) {
    if (q.trim().length() < 2) {
      throw bad("q deve ter ao menos 2 caracteres");
    }
    checkPaging(page, size);
    return PageResponse.of(
        repository.search(q.trim(), filter(type, source, null, false), page, size));
  }

  @Operation(summary = "Detalhe de um item")
  @GetMapping("/content/{id}")
  public Detail detail(@PathVariable long id) {
    return repository.findById(id).orElseThrow(() -> notFound(id));
  }

  @Operation(
      summary = "Comentários de um item",
      description = "Os mais curtidos primeiro (hoje só existem para vídeos do YouTube).")
  @GetMapping("/content/{id}/comments")
  public List<CommentView> comments(
      @PathVariable long id,
      @Parameter(description = "Máximo de comentários (1 a 100)") @RequestParam(defaultValue = "20")
          int limit) {
    if (limit < 1 || limit > 100) {
      throw bad("limit deve estar entre 1 e 100");
    }
    if (!repository.exists(id)) {
      throw notFound(id);
    }
    return repository.comments(id, limit);
  }

  static Filter filter(String type, String source, String influencer, boolean onlyInfluencers) {
    String t = blankToNull(type);
    if (t != null) {
      t = t.toUpperCase(java.util.Locale.ROOT);
      if (!TYPES.contains(t)) {
        throw bad("type deve ser NEWS, VIDEO ou POST");
      }
    }
    return new Filter(t, blankToNull(source), blankToNull(influencer), onlyInfluencers);
  }

  public static void checkPaging(int page, int size) {
    if (page < 0) {
      throw bad("page deve ser 0 ou maior");
    }
    if (size < 1 || size > MAX_SIZE) {
      throw bad("size deve estar entre 1 e " + MAX_SIZE);
    }
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static ResponseStatusException bad(String msg) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
  }

  private static ResponseStatusException notFound(long id) {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Item " + id + " não encontrado");
  }
}
