package ifsc.edu.lll.security;

import ifsc.edu.lll.model.Papel;

import java.time.Instant;

/**
 * Dados do cliente extraídos de um token válido.
 * É o principal do Spring Security.
 */
public record ClienteAutenticado(Long id, String email, Instant expiraEm, Papel papel) {

    public ClienteAutenticado(Long id, String email, Instant expiraEm) {
        this(id, email, expiraEm, Papel.USER);
    }

}