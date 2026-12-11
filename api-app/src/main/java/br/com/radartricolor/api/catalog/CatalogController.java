package br.com.radartricolor.api.catalog;

import br.com.radartricolor.api.content.ContentController;
import br.com.radartricolor.api.content.PageResponse;
import br.com.radartricolor.persistence.readmodel.CatalogReadRepository;
import br.com.radartricolor.persistence.readmodel.CatalogReadRepository.InfluencerView;
import br.com.radartricolor.persistence.readmodel.CatalogReadRepository.SourceView;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.Card;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.Filter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Endpoints de cadastros: fontes e influenciadores. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Catálogo", description = "Fontes e influenciadores")
public class CatalogController {

  private final CatalogReadRepository catalog;
  private final ContentReadRepository content;

  public CatalogController(CatalogReadRepository catalog, ContentReadRepository content) {
    this.catalog = catalog;
    this.content = content;
  }

  @Operation(summary = "Fontes habilitadas", description = "Com a contagem de itens coletados.")
  @GetMapping("/sources")
  public List<SourceView> sources() {
    return catalog.sources();
  }

  @Operation(summary = "Influenciadores ativos")
  @GetMapping("/influencers")
  public List<InfluencerView> influencers() {
    return catalog.influencers();
  }

  @Operation(summary = "Detalhe de um influenciador")
  @GetMapping("/influencers/{slug}")
  public InfluencerView influencer(@PathVariable String slug) {
    return catalog.influencer(slug).orElseThrow(() -> notFound(slug));
  }

  @Operation(summary = "Conteúdo de um influenciador", description = "Mais recentes primeiro.")
  @GetMapping("/influencers/{slug}/content")
  public PageResponse<Card> influencerContent(
      @PathVariable String slug,
      @Parameter(description = "Página, começando em 0") @RequestParam(defaultValue = "0") int page,
      @Parameter(description = "Itens por página (1 a 50)") @RequestParam(defaultValue = "20")
          int size) {
    ContentController.checkPaging(page, size);
    catalog.influencer(slug).orElseThrow(() -> notFound(slug));
    return PageResponse.of(content.feed(new Filter(null, null, slug, false), page, size));
  }

  private static ResponseStatusException notFound(String slug) {
    return new ResponseStatusException(
        HttpStatus.NOT_FOUND, "Influenciador '" + slug + "' não encontrado");
  }
}
