package ifsc.edu.lll.controller;

import ifsc.edu.lll.model.Cliente;
import ifsc.edu.lll.model.Papel;
import ifsc.edu.lll.repository.ClienteRepository;
import ifsc.edu.lll.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "jwt.secret=segredo-muito-seguro-com-mais-de-32-bytes-para-os-testes",
        "jwt.expiration-minutes=30",
        "rate-limit.limit=200",
        "rate-limit.global.limit=200",
        "rate-limit.usuario.limit=200"
})
@DisplayName("UserController — testes de integração para controle do limitador por usuário")
class UserLimitadorIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private JwtService jwtService;

    private Cliente admin;
    private Cliente comum;
    private String tokenAdmin;
    private String tokenComum;

    @BeforeEach
    void setUp() {
        clienteRepository.deleteAll();
        admin = clienteRepository.save(new Cliente(1L, "adminuser", "Admin", "admin@test", Papel.ADMIN));
        comum = clienteRepository.save(new Cliente(2L, "joao", "João", "joao@test", Papel.USER));
        tokenAdmin = jwtService.gerar(admin.getId(), admin.getLogin(), Papel.ADMIN);
        tokenComum = jwtService.gerar(comum.getId(), comum.getLogin(), Papel.USER);
    }

    @Test
    @DisplayName("Sem autenticação retorna 401 em PUT e DELETE /usuarios/{nomeusuario}/limitador")
    void semToken_retorna401() throws Exception {
        mockMvc.perform(put("/usuarios/joao/limitador"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/usuarios/joao/limitador"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Usuário comum recebe 403 ao tentar alterar limitador")
    void usuarioComum_retorna403() throws Exception {
        mockMvc.perform(put("/usuarios/joao/limitador")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenComum))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/usuarios/joao/limitador")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenComum))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin consegue desativar e reativar o limitador do usuário com idempotência")
    void admin_desativaEReativaLimitador() throws Exception {
        // DELETE desativa o limitador
        mockMvc.perform(delete("/usuarios/joao/limitador")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.usuario").value("joao"))
                .andExpect(jsonPath("$.data.limitadorAtivo").value(false));

        assertThat(clienteRepository.findById(comum.getId()).orElseThrow().isLimitadorAtivo()).isFalse();

        // DELETE repetido mantém desativado (idempotente)
        mockMvc.perform(delete("/usuarios/joao/limitador")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.limitadorAtivo").value(false));

        // PUT ativa novamente
        mockMvc.perform(put("/usuarios/joao/limitador")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.usuario").value("joao"))
                .andExpect(jsonPath("$.data.limitadorAtivo").value(true));

        assertThat(clienteRepository.findById(comum.getId()).orElseThrow().isLimitadorAtivo()).isTrue();
    }

    @Test
    @DisplayName("Admin recebe 404 ao tentar alterar limitador de usuário inexistente")
    void admin_usuarioInexistente_retorna404() throws Exception {
        mockMvc.perform(delete("/usuarios/naoexiste/limitador")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdmin))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("OpenAPI /docs-json documenta PUT e DELETE /usuarios/{nomeusuario}/limitador")
    void openapi_documentaEndpointsDeLimitador() throws Exception {
        mockMvc.perform(get("/docs-json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/usuarios/{nomeusuario}/limitador'].put").exists())
                .andExpect(jsonPath("$.paths['/usuarios/{nomeusuario}/limitador'].delete").exists());
    }
}
