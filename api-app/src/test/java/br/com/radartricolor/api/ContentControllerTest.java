package br.com.radartricolor.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.radartricolor.api.catalog.CatalogController;
import br.com.radartricolor.api.content.ContentController;
import br.com.radartricolor.persistence.readmodel.CatalogReadRepository;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository;
import br.com.radartricolor.persistence.readmodel.ContentReadRepository.Card;
import br.com.radartricolor.persistence.readmodel.Page;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({ContentController.class, CatalogController.class})
class ContentControllerTest {

  @Autowired MockMvc mvc;
  @MockitoBean ContentReadRepository content;
  @MockitoBean CatalogReadRepository catalog;

  private static Card card() {
    return new Card(
        1,
        "NEWS",
        "Título",
        "Resumo",
        "https://x/1",
        null,
        null,
        Instant.parse("2026-12-09T09:00:00Z"),
        "ge",
        "ge",
        null,
        null,
        null,
        java.util.Map.of());
  }

  @Test
  void feedDevolvePaginaComTotais() throws Exception {
    when(content.feed(any(), eq(0), eq(20))).thenReturn(new Page<>(List.of(card()), 0, 20, 1));

    mvc.perform(get("/api/v1/feed"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].title").value("Título"))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.last").value(true));
  }

  @Test
  void parametrosInvalidosViram400() throws Exception {
    mvc.perform(get("/api/v1/feed").param("type", "xx")).andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/feed").param("size", "500")).andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/search").param("q", "a")).andExpect(status().isBadRequest());
  }

  @Test
  void itemInexistenteVira404() throws Exception {
    when(content.findById(9)).thenReturn(Optional.empty());
    when(content.exists(9)).thenReturn(false);

    mvc.perform(get("/api/v1/content/9")).andExpect(status().isNotFound());
    mvc.perform(get("/api/v1/content/9/comments")).andExpect(status().isNotFound());
  }

  @Test
  void influenciadorInexistenteVira404() throws Exception {
    when(catalog.influencer("nada")).thenReturn(Optional.empty());

    mvc.perform(get("/api/v1/influencers/nada")).andExpect(status().isNotFound());
  }
}
