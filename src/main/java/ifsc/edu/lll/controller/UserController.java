package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.response.ApiResponse;
import ifsc.edu.lll.model.Log;
import ifsc.edu.lll.service.LogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/usuarios")
@Tag(name = "Usuarios", description = "Histórico de usuários")
public class UserController {

    private final LogService service;

    public UserController(LogService service) {
        this.service = service;
    }

    @GetMapping("/{login}/historico")
    @Operation(summary = "Consultar logs de login",
            description = "Datas em ISO-8601 com fuso (ex.: 2026-12-01T00:00:00Z).")
    public ResponseEntity<ApiResponse<List<Log>>> consultar(
            @Parameter(description = "Login", example = "isaclds", required = true)
            @PathVariable String login) {

        List<Log> logs = service.buscaLogs(login);
        return ResponseEntity.ok(ApiResponse.success(logs));
    }}
