package ifsc.edu.lll.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "logs_acesso", indexes = {
        @Index(name = "idx_log_endpoint", columnList = "endpoint"),
        @Index(name = "idx_log_cliente", columnList = "cliente_id"),
        @Index(name = "idx_log_data", columnList = "data_hora")
})
public class LogAcesso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(length = 100)
    private String usuario;

    @Column(nullable = false, length = 10)
    private String metodo;

    @Column(nullable = false, length = 300)
    private String endpoint;

    @Column(nullable = false)
    private int status;

    @Column(name = "data_hora", nullable = false)
    private Instant dataHora;

    protected LogAcesso() {}

    public LogAcesso(Long clienteId, String usuario, String metodo, String endpoint, int status, Instant dataHora) {
        this.clienteId = clienteId;
        this.usuario = usuario;
        this.metodo = metodo;
        this.endpoint = endpoint;
        this.status = status;
        this.dataHora = dataHora;
    }

    public Long getId() { return id; }
    public Long getClienteId() { return clienteId; }
    public String getUsuario() { return usuario; }
    public String getMetodo() { return metodo; }
    public String getEndpoint() { return endpoint; }
    public int getStatus() { return status; }
    public Instant getDataHora() { return dataHora; }
}