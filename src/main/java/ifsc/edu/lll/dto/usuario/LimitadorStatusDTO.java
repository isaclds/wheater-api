package ifsc.edu.lll.dto.usuario;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de resposta que informa o estado atual do limitador de taxa específico de um usuário.
 */
public record LimitadorStatusDTO(
        @Schema(description = "Login do usuário", example = "isaclds")
        String usuario,

        @Schema(description = "Indica se o limitador específico do usuário está ativo (true) ou se ele é limitado apenas globalmente (false)", example = "true")
        boolean limitadorAtivo
) {}
