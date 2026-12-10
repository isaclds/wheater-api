package ifsc.edu.lll.repository;

import ifsc.edu.lll.model.LogPrevisao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LogPrevisaoRepository extends JpaRepository<LogPrevisao, Long> {

    /**
     * Retorna os registros de consultas de previsão realizadas pelo usuário.
     */
    List<LogPrevisao> findByNomeIgnoreCase(String nome);
}
