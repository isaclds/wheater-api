package ifsc.edu.lll.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "clientes", uniqueConstraints = @UniqueConstraint(columnNames = "github_id"))
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "github_id", nullable = false)
    private Long githubId;

    @Column(nullable = false, length = 100)
    private String login;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(length = 150)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Papel papel = Papel.USER;

    // Indica se o limitador de taxa específico do usuário está ativo (true por padrão).
    // Quando false, o usuário fica sujeito apenas ao limitador global do backend.
    @Column(name = "limitador_ativo", nullable = false)
    private boolean limitadorAtivo = true;

    @Column(name = "bloqueado", nullable = false)
    private boolean bloqueado;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm = Instant.now();

    protected Cliente() {}

    public Cliente(Long githubId, String login, String nome, String email, Papel papel, boolean bloqueado) {
        this.githubId = githubId;
        this.login = login;
        this.nome = nome;
        this.email = email;
        this.papel = papel;
        this.criadoEm = Instant.now();
        this.bloqueado = bloqueado;
    }

    public Long getId() { return id; }
    public Long getGithubId() { return githubId; }
    public String getLogin() { return login; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public Papel getPapel() { return papel; }
    public boolean isLimitadorAtivo() { return limitadorAtivo; }
    public Instant getCriadoEm() { return criadoEm; }

    public void setLimitadorAtivo(boolean limitadorAtivo) {
        this.limitadorAtivo = limitadorAtivo;
    }

    public boolean isBloqueado() {
        return bloqueado;
    }

    public void setBloqueado(boolean bloqueado) {
        this.bloqueado = bloqueado;
    }

    public void atualizarPerfil(String login, String nome, String email, Papel papel) {
        this.login = login;
        this.nome = nome;
        this.email = email;
        this.papel = papel;
    }
}