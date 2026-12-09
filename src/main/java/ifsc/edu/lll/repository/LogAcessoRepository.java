package ifsc.edu.lll.repository;

import ifsc.edu.lll.model.LogAcesso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface LogAcessoRepository extends JpaRepository<LogAcesso, Long>, JpaSpecificationExecutor<LogAcesso> {
}