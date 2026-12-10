package ifsc.edu.lll.dto.usuario;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de resposta para o histórico agregado de consultas de previsão por localidade do usuário.
 */
public record PrevisaoHistoricoDTO(
        @Schema(description = "Localidade consultada", example = "palhoça")
        String local,

        @Schema(description = "Quantidade de consultas realizadas para esta localidade", example = "2")
        long qntConsultas
) {}
