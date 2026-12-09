package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.response.ApiResponse;
import ifsc.edu.lll.dto.viagem.ViagemRequestDTO;
import ifsc.edu.lll.dto.viagem.ViagemResponseDTO;
import ifsc.edu.lll.service.ViagemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/previsao/viagem")
@Tag(name = "Planejamento de Viagem", description = "Previsão climática consolidada para roteiros com múltiplas paradas")
public class ViagemController {

    private final ViagemService viagemService;

    public ViagemController(ViagemService viagemService) {
        this.viagemService = viagemService;
    }

    @PostMapping
    @Operation(
            summary = "Planejar clima do roteiro de viagem",
            description = "Recebe um roteiro com até 10 paradas em ordem e retorna o clima diário de cada parada "
                    + "para o período informado (máximo de 16 dias por parada). Datas passadas consultam o NASA POWER, "
                    + "datas a partir de hoje (até 16 dias à frente) consultam o Open-Meteo e períodos mistos combinam ambos."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Previsão do roteiro retornada com sucesso",
                    content = @Content(schema = @Schema(implementation = ViagemResponseDTO.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Cidade/país não encontrado ou previsão indisponível para o período solicitado"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "422",
                    description = "Dados do roteiro inválidos (lista vazia, mais de 10 paradas, período incoerente ou acima de 16 dias)"
            )
    })
    public ResponseEntity<ApiResponse<ViagemResponseDTO>> planejar(@Valid @RequestBody ViagemRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success(viagemService.planejar(request)));
    }
}
