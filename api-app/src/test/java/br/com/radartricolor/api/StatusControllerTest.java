package br.com.radartricolor.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.radartricolor.api.status.StatusController;
import br.com.radartricolor.persistence.readmodel.StatusReadRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StatusController.class)
class StatusControllerTest {

  @Autowired MockMvc mvc;
  @MockitoBean StatusReadRepository repository;

  @Test
  void devolveUltimaColetaComEtag() throws Exception {
    when(repository.lastCompletedRun())
        .thenReturn(
            Optional.of(
                new StatusReadRepository.LastRun(
                    7,
                    "SUCCESS",
                    Instant.parse("2026-12-09T09:00:00Z"),
                    Instant.parse("2026-12-09T09:03:00Z"))));

    mvc.perform(get("/api/v1/status"))
        .andExpect(status().isOk())
        .andExpect(header().string("ETag", "\"run-7\""))
        .andExpect(jsonPath("$.lastRunStatus").value("SUCCESS"))
        .andExpect(jsonPath("$.updatedAt").value("2026-12-09T09:03:00Z"));
  }

  @Test
  void semColetaAindaDevolveCamposNulos() throws Exception {
    when(repository.lastCompletedRun()).thenReturn(Optional.empty());

    mvc.perform(get("/api/v1/status"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lastRunId").isEmpty());
  }
}
