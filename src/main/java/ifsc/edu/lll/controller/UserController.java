package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.response.ApiResponse;
import ifsc.edu.lll.dto.usuario.LoginHistoricoDTO;
import ifsc.edu.lll.model.Papel;
import ifsc.edu.lll.security.ClienteAutenticado;
import ifsc.edu.lll.service.LogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/usuarios")
@Tag(name = "Usuários", description = "Histórico de logins dos usuários")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final LogService service;

    public UserController(LogService service) {
        this.service = service;
    }

    @GetMapping("/{nomeusuario}/historico")
    @Operation(
            summary = "Consultar histórico de logins do usuário",
            description = "Retorna a lista de datas e horários de login do usuário informado. "
                    + "Acessível apenas para administradores ou para o próprio usuário autenticado."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Histórico retornado com sucesso",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = LoginHistoricoDTO.class)))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Não autenticado ou token ausente/inválido"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "Acesso negado (apenas administradores ou o próprio usuário podem consultar)"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Usuário não encontrado ou sem registros de login"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "429",
                    description = "Limite de requisições excedido"
            )
    })
    public ResponseEntity<ApiResponse<List<LoginHistoricoDTO>>> consultar(
            @Parameter(description = "Nome de usuário (login do GitHub)", example = "isaclds", required = true)
            @PathVariable String nomeusuario,
            //A anotação @AuthenticationPrincipal do Spring Security lê SecurityContextHolder.getContext()
            // .getAuthentication().getPrincipal() e injeta esse mesmo objeto ClienteAutenticado diretamente no parâmetro do método
            @AuthenticationPrincipal ClienteAutenticado autenticado) {

        // Valida autorização antes de consultar o banco para evitar enumeração de usuários (403 antes de 404).
        // No JWT emitido pelo OAuth2LoginSuccessHandler, o login do usuário é armazenado no subject (campo email()).
        boolean ehAdmin = autenticado.papel() == Papel.ADMIN;
        boolean ehProprioUsuario = autenticado.email() != null
                && autenticado.email().equalsIgnoreCase(nomeusuario);

        if (!ehAdmin && !ehProprioUsuario) {
            throw new AccessDeniedException("Apenas administradores ou o próprio usuário podem acessar este histórico");
        }

        List<LoginHistoricoDTO> historico = service.buscarHistorico(nomeusuario);
        return ResponseEntity.ok(ApiResponse.success(historico));
    }
}
