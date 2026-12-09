package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.auth.PerfilDTO;
import ifsc.edu.lll.dto.response.ApiResponse;
import ifsc.edu.lll.repository.ClienteRepository;
import ifsc.edu.lll.security.ClienteAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação", description = "Login via GitHub (OAuth2) e perfil do usuário autenticado")
public class AuthController {

    private final ClienteRepository repo;

    public AuthController(ClienteRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/me")
    @Operation(summary = "Perfil do usuário autenticado",
            description = "Retorna os dados cadastrais do dono do token JWT. O login em si é feito "
                    + "abrindo /oauth2/authorization/github no navegador.")
    public ResponseEntity<ApiResponse<PerfilDTO>> me(@AuthenticationPrincipal ClienteAutenticado cliente) {
        return repo.findById(cliente.id())
                .map(c -> ResponseEntity.ok(ApiResponse.success(PerfilDTO.de(c))))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Cliente não encontrado", null)));
    }
}