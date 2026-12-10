package ifsc.edu.lll.service;

import ifsc.edu.lll.dto.usuario.PrevisaoHistoricoDTO;
import ifsc.edu.lll.model.LogPrevisao;
import ifsc.edu.lll.repository.LogPrevisaoRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Serviço responsável por registrar consultas de previsão e consultar o histórico agregado por localidade.
 */
@Service
public class LogPrevisaoService {

    private final LogPrevisaoRepository repository;

    public LogPrevisaoService(LogPrevisaoRepository repository) {
        this.repository = repository;
    }

    /**
     * Persiste no banco uma consulta de previsão realizada por um usuário autenticado.
     */
    public void registrar(String nome, String cidade, Instant instante) {
        repository.save(new LogPrevisao(nome, cidade, instante));
    }

    /**
     * Busca o histórico de consultas de previsão de um usuário agrupado por localidade.
     * Lança {@link IllegalArgumentException} (mapeada para HTTP 404 no GlobalExceptionHandler)
     * caso não existam registros para o login informado.
     */
    public List<PrevisaoHistoricoDTO> buscarHistorico(String nome) {
        List<LogPrevisao> logs = this.repository.findByNomeIgnoreCase(nome);
        if (logs.isEmpty()) {
            throw new IllegalArgumentException("Usuário não encontrado");
        }
        return logs.stream()
                .filter(log -> log.getCidade() != null && !log.getCidade().isBlank())
                .collect(Collectors.groupingBy(
                        log -> log.getCidade().toLowerCase(Locale.ROOT),
                        Collectors.counting()
                ))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(entry -> new PrevisaoHistoricoDTO(entry.getKey(), entry.getValue()))
                .toList();
    }
}
