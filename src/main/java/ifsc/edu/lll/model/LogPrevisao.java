package ifsc.edu.lll.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "logs_previsao")
public class LogPrevisao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 100, nullable = false)
    private String nome;

    @Column(length = 200, nullable = false)
    private String cidade;

    @Column(name = "data_hora", nullable = false)
    private Instant dataHora;

    protected LogPrevisao() {}

    public LogPrevisao(String nome, String cidade, Instant dataHora) {
        this.nome = nome;
        this.cidade = cidade;
        this.dataHora = dataHora;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getCidade() { return cidade; }
    public Instant getDataHora() { return dataHora; }
}
