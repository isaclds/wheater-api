package ifsc.edu.lll.dto.viagem;

import ifsc.edu.lll.dto.shared.DadosClimaticos;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Parada do roteiro com o clima de cada dia")
public record ParadaResponseDTO(
        @Schema(description = "País da parada", example = "Brasil")
        String pais,
        @Schema(description = "Cidade da parada", example = "Florianópolis")
        String cidade,
        @Schema(description = "Primeiro dia na cidade (yyyy-MM-dd)", example = "2026-10-15")
        LocalDate dataInicio,
        @Schema(description = "Último dia na cidade (yyyy-MM-dd)", example = "2026-10-18")
        LocalDate dataFim,
        @Schema(description = "Clima diário do período, em ordem de data")
        List<DadosClimaticos> dias
) {}
