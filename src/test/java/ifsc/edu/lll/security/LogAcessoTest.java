package ifsc.edu.lll.security;

import ifsc.edu.lll.model.LogAcesso;
import ifsc.edu.lll.model.Papel;
import ifsc.edu.lll.repository.LogAcessoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "jwt.secret=segredo-muito-seguro-com-mais-de-32-bytes-para-os-testes",
        "jwt.expiration-minutes=30",
        "rate-limit.limit=200"
})
@DisplayName("Auditoria — registro e consulta de logs de acesso")
class LogAcessoTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private LogAcessoRepository logs;

    @BeforeEach
    void limpar() {
        logs.deleteAll();
    }

    @Test
    @DisplayName("Acesso autenticado é gravado com usuário, endpoint e status")
    void acessoAutenticadoEhRegistrado() throws Exception {
        String token = jwtService.gerar(7L, "ana-gh", Papel.USER);

        mockMvc.perform(get("/alertas").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));

        List<LogAcesso> gravados = logs.findAll();
        assertThat(gravados).hasSize(1);
        assertThat(gravados.get(0).getClienteId()).isEqualTo(7L);
        assertThat(gravados.get(0).getUsuario()).isEqualTo("ana-gh");
        assertThat(gravados.get(0).getEndpoint()).isEqualTo("/alertas");
    }

    @Test
    @DisplayName("Acesso sem token é gravado como anônimo, com o status 401")
    void acessoAnonimoEhRegistrado() throws Exception {
        mockMvc.perform(get("/alertas")).andExpect(status().isUnauthorized());

        LogAcesso log = logs.findAll().get(0);
        assertThat(log.getClienteId()).isNull();
        assertThat(log.getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("/admin/logs: sem token 401, USER 403, ADMIN 200")
    void consultaRestritaAAdministradores() throws Exception {
        mockMvc.perform(get("/admin/logs")).andExpect(status().isUnauthorized());

        String user = jwtService.gerar(1L, "comum", Papel.USER);
        mockMvc.perform(get("/admin/logs").header(HttpHeaders.AUTHORIZATION, "Bearer " + user))
                .andExpect(status().isForbidden());

        String admin = jwtService.gerar(2L, "chefe", Papel.ADMIN);
        mockMvc.perform(get("/admin/logs").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk());
    }
}