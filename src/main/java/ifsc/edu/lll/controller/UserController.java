package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.response.ApiResponse;
import ifsc.edu.lll.model.Log;
import ifsc.edu.lll.service.LogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/usuarios")
@Tag(name = "Usuarios", description = "Histórico de usuários")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final LogService service;

    public UserController(LogService service) {
        this.service = service;
    }

    @GetMapping("/{login}/historico")
    @Operation(summary = "Consultar logs de login",
            description = "Datas em ISO-8601 com fuso (ex.: 2026-12-01T00:00:00Z).")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Histórico encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Não autenticado ou token ausente/inválido"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário sem registros de login"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Limite de requisições excedido")
    })
    public ResponseEntity<ApiResponse<List<Log>>> consultar(
            @Parameter(description = "Login", example = "isaclds", required = true)
            @PathVariable String login) {

        List<Log> logs = service.buscaLogs(login);
        return ResponseEntity.ok(ApiResponse.success(logs));
    }
}
