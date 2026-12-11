package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.response.ApiResponse;
import ifsc.edu.lll.dto.usuario.LimitadorStatusDTO;
import ifsc.edu.lll.dto.usuario.LoginHistoricoDTO;
import ifsc.edu.lll.dto.usuario.PrevisaoHistoricoDTO;
import ifsc.edu.lll.model.Cliente;
import ifsc.edu.lll.model.Papel;
import ifsc.edu.lll.repository.ClienteRepository;
import ifsc.edu.lll.security.ClienteAutenticado;
import ifsc.edu.lll.service.ClienteService;
import ifsc.edu.lll.service.LogPrevisaoService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/usuarios")
@Tag(name = "Usuários", description = "Histórico de logins, consultas de previsão e limitador dos usuários")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final LogService service;
    private final LogPrevisaoService logPrevisaoService;
    private final ClienteService clienteService;
    private final ClienteRepository clienteRepository;

    public UserController(LogService service,
                          LogPrevisaoService logPrevisaoService,
                          ClienteRepository clienteRepository,
                          ClienteService clienteService) {
        this.service = service;
        this.logPrevisaoService = logPrevisaoService;
        this.clienteRepository = clienteRepository;
        this.clienteService = clienteService;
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

        if (!validaCliente(autenticado, nomeusuario))
            throw new AccessDeniedException("Apenas administradores ou o próprio usuário podem acessar este histórico");

        List<LoginHistoricoDTO> historico = service.buscarHistorico(nomeusuario);
        return ResponseEntity.ok(ApiResponse.success(historico));
    }

    @GetMapping("/{nomeusuario}/historico/previsao")
    @Operation(
            summary = "Consultar histórico de previsões do usuário",
            description = "Retorna as localidades consultadas em /previsao pelo usuário informado com a respectiva "
                    + "quantidade de consultas. Acessível apenas para administradores ou para o próprio usuário autenticado."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Histórico de previsões retornado com sucesso",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = PrevisaoHistoricoDTO.class)))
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
                    description = "Usuário não encontrado ou sem registros de consultas de previsão"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "429",
                    description = "Limite de requisições excedido"
            )
    })
    public ResponseEntity<ApiResponse<List<PrevisaoHistoricoDTO>>> consultarHistoricoPrevisao(
            @Parameter(description = "Nome de usuário (login do GitHub)", example = "isaclds", required = true)
            @PathVariable String nomeusuario,
            @AuthenticationPrincipal ClienteAutenticado autenticado) {

        if (!validaCliente(autenticado, nomeusuario))
            throw new AccessDeniedException("Apenas administradores ou o próprio usuário podem acessar este histórico");

        List<PrevisaoHistoricoDTO> historico = logPrevisaoService.buscarHistorico(nomeusuario);
        return ResponseEntity.ok(ApiResponse.success(historico));
    }

    @PutMapping("/{nomeusuario}/limitador")
    @Operation(
            summary = "Ativar limitador de taxa específico do usuário",
            description = "Ativa o limitador individual do usuário (caso não esteja ativo). "
                    + "Rota exclusiva para administradores."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Limitador específico do usuário ativado",
                    content = @Content(schema = @Schema(implementation = LimitadorStatusDTO.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Não autenticado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso negado (somente administradores)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Limite de requisições excedido")
    })
    public ResponseEntity<ApiResponse<LimitadorStatusDTO>> ativarLimitador(
            @Parameter(description = "Nome de usuário (login do GitHub)", example = "isaclds", required = true)
            @PathVariable String nomeusuario) {
        return ResponseEntity.ok(ApiResponse.success(atualizarLimitador(nomeusuario, true)));
    }

    @DeleteMapping("/{nomeusuario}/limitador")
    @Operation(
            summary = "Desativar limitador de taxa específico do usuário",
            description = "Desativa o limitador individual do usuário (caso esteja ativo), "
                    + "fazendo com que ele fique limitado apenas pelo limitador global. "
                    + "Rota exclusiva para administradores."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Limitador específico do usuário desativado",
                    content = @Content(schema = @Schema(implementation = LimitadorStatusDTO.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Não autenticado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso negado (somente administradores)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Limite de requisições excedido")
    })
    public ResponseEntity<ApiResponse<LimitadorStatusDTO>> desativarLimitador(
            @Parameter(description = "Nome de usuário (login do GitHub)", example = "isaclds", required = true)
            @PathVariable String nomeusuario) {
        return ResponseEntity.ok(ApiResponse.success(atualizarLimitador(nomeusuario, false)));
    }


    @GetMapping("/{nomeusuario}")
    @Operation(
            summary = "Obtém estado usuário"
    )
    public ResponseEntity<ApiResponse<String>> obtemEstadoUsuario(
            @Parameter(description = "Nome de usuário (login do GitHub)", example = "isaclds", required = true)
            @PathVariable String nomeusuario) {
        boolean bloqueado = this.clienteService.verificaAcessoUsuario(nomeusuario);
        String str = "Ativo";
        if (bloqueado) str = "Desativado";
        return ResponseEntity.ok(ApiResponse.success(str));
    }


    @PutMapping("/{nomeusuario}")
    @Operation(
            summary = "Ativa usuário"
    )
    public ResponseEntity<ApiResponse<String>> ativaUsuario(
            @Parameter(description = "Nome de usuário (login do GitHub)", example = "isaclds", required = true)
            @PathVariable String nomeusuario) {
            this.clienteService.ativaUsuario(nomeusuario);
            return ResponseEntity.ok(ApiResponse.success("Ativado"));
    }

    @DeleteMapping("/{nomeusuario}")
    @Operation(
            summary = "Desativa usuário"
    )
    public ResponseEntity<ApiResponse<String>> desativaUsuario(
            @Parameter(description = "Nome de usuário (login do GitHub)", example = "isaclds", required = true)
            @PathVariable String nomeusuario) {
        this.clienteService.desativaUsuario(nomeusuario);
        return ResponseEntity.ok(ApiResponse.success("Desativado"));
    }

    /**
     * Atualiza de forma idempotente o modo de limitação de taxa do usuário no banco.
     * A restrição de acesso a administradores é garantida pelo SecurityConfig em /usuarios/*&#47;limitador.
     */
    private LimitadorStatusDTO atualizarLimitador(String nomeusuario, boolean ativo) {
        Cliente cliente = clienteRepository.findByLoginIgnoreCase(nomeusuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado"));
        cliente.setLimitadorAtivo(ativo);
        clienteRepository.save(cliente);
        return new LimitadorStatusDTO(cliente.getLogin(), cliente.isLimitadorAtivo());
    }

    private boolean validaCliente(ClienteAutenticado autenticado, String nomeusuario){
        if (autenticado == null) {
            return false;
        }
        // Valida autorização antes de consultar o banco para evitar enumeração de usuários (403 antes de 404).
        // No JWT emitido pelo OAuth2LoginSuccessHandler, o login do usuário é armazenado no subject (campo email()).
        boolean ehAdmin = autenticado.papel() == Papel.ADMIN;
        boolean ehProprioUsuario = autenticado.email() != null
                && autenticado.email().equalsIgnoreCase(nomeusuario);

        return ehAdmin || ehProprioUsuario;
    }
}
