package ifsc.edu.lll.service;

import ifsc.edu.lll.model.Log;
import ifsc.edu.lll.repository.LogRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Executor;

@Component
public class LogService {

    private final LogRepository repository;

    public LogService(LogRepository repository) {
        this.repository = repository;
    }

    public void logga(long id, String login, Date data, Instant instante) {
        Log log = new Log(id, login, instante);
        repository.save(log);
    }

    public List<Log> buscaLogs(String login) {
        List<Log>  logs = this.repository.findLogsByLogin(login);
        if (logs.isEmpty()) throw new IllegalArgumentException("usuario_inexistente");
        return logs;
    }
}
