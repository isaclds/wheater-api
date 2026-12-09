package ifsc.edu.lll.repository;

import ifsc.edu.lll.model.Log;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LogRepository extends JpaRepository<Log, Long> {

    /**
     * Retorna os registros de login do usuário ordenados do mais recente para o mais antigo.
     */
    List<Log> findByLoginOrderByDataHoraDesc(String login);
}
