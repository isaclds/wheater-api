package ifsc.edu.lll.repository;

import ifsc.edu.lll.model.Log;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface LogRepository  extends JpaRepository<Log, Long>, JpaSpecificationExecutor<Log> {
    List<Log> findLogsByLogin(String login);
}
