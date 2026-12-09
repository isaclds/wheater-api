package ifsc.edu.lll.service;

import ifsc.edu.lll.dto.usuario.LoginHistoricoDTO;
import ifsc.edu.lll.model.Log;
import ifsc.edu.lll.repository.LogRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Serviço responsável por registrar logins realizados e consultar o histórico de acessos por usuário.
 */
@Service
public class LogService {

    private final LogRepository repository;

    public LogService(LogRepository repository) {
        this.repository = repository;
    }

    /**
     * Persiste no banco o momento em que o usuário iniciou sessão via OAuth2.
     */
    public void registrarLogin(long clienteId, String login, Instant instante) {
        repository.save(new Log(clienteId, login, instante));
    }

    /**
     * Busca o histórico de logins de um usuário e converte cada registro para {@link LoginHistoricoDTO}.
     * Lança {@link IllegalArgumentException} (mapeada para HTTP 404 no GlobalExceptionHandler)
     * caso não existam registros para o login informado.
     */
    public List<LoginHistoricoDTO> buscarHistorico(String login) {
        List<Log> logs = this.repository.findByLoginOrderByDataHoraDesc(login);
        if (logs.isEmpty()) {
            throw new IllegalArgumentException("Usuário não encontrado");
        }
        return logs.stream()
                .map(log -> LoginHistoricoDTO.de(log.getDataHora()))
                .toList();
    }
}
