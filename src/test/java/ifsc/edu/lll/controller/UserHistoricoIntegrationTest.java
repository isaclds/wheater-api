package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.shared.DadosClimaticos;
import ifsc.edu.lll.model.Log;
import ifsc.edu.lll.model.Papel;
import ifsc.edu.lll.repository.LogPrevisaoRepository;
import ifsc.edu.lll.repository.LogRepository;
import ifsc.edu.lll.security.JwtService;
import ifsc.edu.lll.service.PrevisaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "jwt.secret=segredo-muito-seguro-com-mais-de-32-bytes-para-os-testes",
        "jwt.expiration-minutes=30",
        "rate-limit.limit=200",
        "rate-limit.global.limit=200",
        "rate-limit.usuario.limit=200",
        "rate-limit.previsao.limit=200"
})
@DisplayName("UserController — testes de integração para histórico de logins e previsões")
class UserHistoricoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private LogRepository logRepository;

    @Autowired
    private LogPrevisaoRepository logPrevisaoRepository;

    @MockitoBean
    private PrevisaoService previsaoService;

    private String tokenJoao;
    private String tokenMaria;
    private String tokenAdmin;

    @BeforeEach
    void setUp() {
        logRepository.deleteAll();
        logPrevisaoRepository.deleteAll();
        tokenJoao = jwtService.gerar(1L, "joao", Papel.USER);
        tokenMaria = jwtService.gerar(2L, "maria", Papel.USER);
        tokenAdmin = jwtService.gerar(3L, "adminuser", Papel.ADMIN);
    }

    @Test
    @DisplayName("GET /usuarios/{nomeusuario}/historico valida autenticação e autorização corretamente")
    void historicoLogins_autorizacaoEValidacao() throws Exception {
        logRepository.save(new Log(1L, "joao", Instant.now()));

        mockMvc.perform(get("/usuarios/joao/historico"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/usuarios/joao/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMaria))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/usuarios/joao/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenJoao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));

        mockMvc.perform(get("/usuarios/joao/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));

        mockMvc.perform(get("/usuarios/maria/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMaria))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Consultas em /previsao autenticadas são registradas e agregadas em /usuarios/{nomeusuario}/historico/previsao")
    void historicoPrevisao_registraEConsultaAgregado() throws Exception {
        DadosClimaticos clima = new DadosClimaticos(
                LocalDate.now(), 22.0, 26.0, 18.0, 0.0, 70.0, 5.0, "CEU_LIMPO", "OPEN_METEO");
        when(previsaoService.buscaPrevisaoPorCidade(anyString(), anyString(), any(LocalDate.class)))
                .thenReturn(clima);

        // Consulta anônima não deve gerar registro de histórico de previsão
        mockMvc.perform(get("/previsao/Brasil/SC/Palhoça"))
                .andExpect(status().isOk());
        assertThat(logPrevisaoRepository.findAll()).isEmpty();

        // Consultas autenticadas de joao
        mockMvc.perform(get("/previsao/Brasil/SC/Palhoça")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenJoao))
                .andExpect(status().isOk());
        mockMvc.perform(get("/previsao/Brasil/SC/palhoça")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenJoao))
                .andExpect(status().isOk());
        mockMvc.perform(get("/previsao/Brasil/SC/Florianópolis")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenJoao))
                .andExpect(status().isOk());

        // Sem token -> 401
        mockMvc.perform(get("/usuarios/joao/historico/previsao"))
                .andExpect(status().isUnauthorized());

        // Outro usuário -> 403
        mockMvc.perform(get("/usuarios/joao/historico/previsao")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMaria))
                .andExpect(status().isForbidden());

        // Próprio usuário -> 200 com contagem agregada
        mockMvc.perform(get("/usuarios/joao/historico/previsao")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenJoao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].local").value("palhoça"))
                .andExpect(jsonPath("$.data[0].qntConsultas").value(2))
                .andExpect(jsonPath("$.data[1].local").value("florianópolis"))
                .andExpect(jsonPath("$.data[1].qntConsultas").value(1));

        // Admin também pode consultar
        mockMvc.perform(get("/usuarios/joao/historico/previsao")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));

        // Usuário sem registros -> 404
        mockMvc.perform(get("/usuarios/maria/historico/previsao")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMaria))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("OpenAPI /docs-json documenta GET /usuarios/{nomeusuario}/historico/previsao")
    void openapi_documentaHistoricoPrevisao() throws Exception {
        mockMvc.perform(get("/docs-json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/usuarios/{nomeusuario}/historico'].get").exists())
                .andExpect(jsonPath("$.paths['/usuarios/{nomeusuario}/historico/previsao'].get").exists());
    }
}
