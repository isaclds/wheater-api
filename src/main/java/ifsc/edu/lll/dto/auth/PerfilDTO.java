package ifsc.edu.lll.dto.auth;

import ifsc.edu.lll.model.Cliente;
import ifsc.edu.lll.model.Papel;

public record PerfilDTO(Long id, String login, String nome, String email, Papel papel) {

    public static PerfilDTO de(Cliente c) {
        return new PerfilDTO(c.getId(), c.getLogin(), c.getNome(), c.getEmail(), c.getPapel());
    }
}