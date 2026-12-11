package ifsc.edu.lll.service;

import ifsc.edu.lll.model.Cliente;
import ifsc.edu.lll.repository.ClienteRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ClienteService {

    private final ClienteRepository repository;

    public ClienteService(ClienteRepository repository) {this.repository = repository;}

    public void ativaUsuario(String name){
        Cliente usuario = this.obtemCliente(name);
        usuario.setBloqueado(false);
    }

    public void desativaUsuario(String name){
        Cliente usuario = this.obtemCliente(name);
        usuario.setBloqueado(true);
    }

    public boolean verificaAcessoUsuario(String name){
       Cliente usuario = this.obtemCliente(name);
       return usuario.isBloqueado();
    }

    private Cliente obtemCliente(String name) {
        return this.repository.findByLoginIgnoreCase(name).
                orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado"));
    }
}
