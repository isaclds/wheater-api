package ifsc.edu.lll.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "logs")
public class Log {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(length = 100, nullable = false)
    private String login;

    @Column(name = "data_hora", nullable = false)
    private Instant dataHora;

    protected Log() {}

    public Log(Long clienteId, String login, Instant dataHora) {
        this.clienteId = clienteId;
        this.login = login;
        this.dataHora = dataHora;
    }

    public Long getId() { return id; }
    public Long getClienteId() { return clienteId; }
    public String getLogin() { return login; }
    public Instant getDataHora() { return dataHora; }
}
