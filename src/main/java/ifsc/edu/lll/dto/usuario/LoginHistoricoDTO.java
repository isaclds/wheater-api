package ifsc.edu.lll.dto.usuario;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * DTO de resposta para cada registro de login no histórico do usuário,
 * formatado com data e horário separados conforme especificado.
 */
public record LoginHistoricoDTO(
        @Schema(description = "Data do login (YYYY-MM-DD)", example = "2026-12-08")
        String data,

        @Schema(description = "Horário do login (HH:mm:ss)", example = "21:24:23")
        String horario
) {
    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter FORMATO_HORARIO = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * Converte um {@link Instant} persistido no banco para data e horário no fuso do servidor.
     */
    public static LoginHistoricoDTO de(Instant instante) {
        ZonedDateTime zdt = instante.atZone(ZoneId.systemDefault());
        return new LoginHistoricoDTO(
                zdt.format(FORMATO_DATA),
                zdt.format(FORMATO_HORARIO)
        );
    }
}
