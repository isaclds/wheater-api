package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.response.ApiResponse;
import ifsc.edu.lll.model.LogAcesso;
import ifsc.edu.lll.repository.LogAcessoRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/admin/logs")
@Tag(name = "Auditoria", description = "Histórico de acessos à API (somente administradores)")
public class AdminLogController {

    private static final int LIMITE_MAXIMO = 1000;

    private final LogAcessoRepository repo;

    public AdminLogController(LogAcessoRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    @Operation(summary = "Consultar logs de acesso",
            description = "Todos os filtros são opcionais e combinados. Retorna os mais recentes primeiro. "
                    + "Datas em ISO-8601 com fuso (ex.: 2026-12-01T00:00:00Z).")
    public ResponseEntity<ApiResponse<List<LogAcesso>>> consultar(
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) String endpoint,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Instant inicio,
            @RequestParam(required = false) Instant fim,
            @RequestParam(defaultValue = "100") int limite) {

        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "inicio deve ser anterior a fim", null));
        }

        Specification<LogAcesso> filtro = Specification.unrestricted();
        if (clienteId != null) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("clienteId"), clienteId));
        }
        if (endpoint != null) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("endpoint"), endpoint));
        }
        if (status != null) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("status"), status));
        }
        if (inicio != null) {
            filtro = filtro.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.<Instant>get("dataHora"), inicio));
        }
        if (fim != null) {
            filtro = filtro.and((r, q, cb) -> cb.lessThanOrEqualTo(r.<Instant>get("dataHora"), fim));
        }

        int tamanho = Math.min(Math.max(limite, 1), LIMITE_MAXIMO);
        List<LogAcesso> logs = repo.findAll(filtro,
                PageRequest.of(0, tamanho, Sort.by(Sort.Direction.DESC, "dataHora"))).getContent();
        return ResponseEntity.ok(ApiResponse.success(logs));
    }
}