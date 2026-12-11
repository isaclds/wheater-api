package ifsc.edu.lll.service;

import ifsc.edu.lll.model.Cliente;
import ifsc.edu.lll.repository.ClienteRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ClienteService {

    private final ClienteRepository repository;
    private final ClienteRepository clienteRepository;

    public ClienteService(ClienteRepository repository, ClienteRepository clienteRepository) {this.repository = repository;
        this.clienteRepository = clienteRepository;
    }

    public void ativaUsuario(String name){
        Cliente usuario = this.obtemCliente(name);
        usuario.setBloqueado(false);
        salvaCliente(usuario);
    }

    public void desativaUsuario(String name){
        Cliente usuario = this.obtemCliente(name);
        usuario.setBloqueado(true);
        salvaCliente(usuario);
    }

    public boolean verificaAcessoUsuario(String name){
       Cliente usuario = this.obtemCliente(name);
       return usuario.isBloqueado();
    }

    private void salvaCliente (Cliente cliente){
        this.repository.save(cliente);
    }

    private Cliente obtemCliente(String name) {
        return this.repository.findByLoginIgnoreCase(name).
                orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado"));
    }
}