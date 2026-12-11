package br.com.radartricolor.api.status;

import br.com.radartricolor.persistence.readmodel.StatusReadRepository;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/v1/status: quando foi a última coleta (o front mostra "atualizado hoje às 06:0x"). */
@RestController
@RequestMapping("/api/v1/status")
public class StatusController {

  /** Resposta pública; datas em UTC, o front converte para o horário de Brasília. */
  public record StatusResponse(Long lastRunId, String lastRunStatus, Instant updatedAt) {}

  private final StatusReadRepository repository;

  public StatusController(StatusReadRepository repository) {
    this.repository = repository;
  }

  @GetMapping
  public ResponseEntity<StatusResponse> status() {
    return repository
        .lastCompletedRun()
        .map(
            r ->
                ResponseEntity.ok()
                    .eTag("\"run-" + r.id() + "\"")
                    .body(new StatusResponse(r.id(), r.status(), r.finishedAt())))
        .orElseGet(() -> ResponseEntity.ok(new StatusResponse(null, null, null)));
  }
}
