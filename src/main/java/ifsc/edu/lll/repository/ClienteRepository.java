package ifsc.edu.lll.repository;

import ifsc.edu.lll.model.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ClienteRepository extends JpaRepository<Cliente, Long> {
    Optional<Cliente> findByGithubId(Long githubId);

    Optional<Cliente> findByLoginIgnoreCase(String login);

    Optional<Cliente> findByNomeIgnoreCase(String nome);

}