package ifsc.edu.lll.security;

import ifsc.edu.lll.model.Cliente;
import ifsc.edu.lll.model.Papel;
import ifsc.edu.lll.repository.ClienteRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("RateLimitFilter — testes unitários para controle de taxa de requisições")
class RateLimitFilterTest {

    private RateLimitFilter filter;

    @BeforeEach
    void setUp() {
        // Limite de 2 requisições por janela de 200ms para testes rápidos
        filter = new RateLimitFilter(2, 200, true);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Requisições dentro do limite passam normalmente pelo filtro")
    void dentroDoLimite_permiteRequisicao() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/previsao/BR");
        request.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    @DisplayName("Requisições que excedem o limite retornam HTTP 429 com envelope padronizado")
    void excedeuLimite_retorna429ComEnvelope() throws Exception {
        String ip = "10.0.0.2";

        // 1ª requisição - OK
        MockHttpServletRequest req1 = new MockHttpServletRequest("GET", "/previsao/BR");
        req1.setRemoteAddr(ip);
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        filter.doFilter(req1, res1, new MockFilterChain());
        assertThat(res1.getStatus()).isEqualTo(200);

        // 2ª requisição - OK
        MockHttpServletRequest req2 = new MockHttpServletRequest("GET", "/previsao/BR");
        req2.setRemoteAddr(ip);
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        filter.doFilter(req2, res2, new MockFilterChain());
        assertThat(res2.getStatus()).isEqualTo(200);

        // 3ª requisição - Bloqueada com 429
        MockHttpServletRequest req3 = new MockHttpServletRequest("GET", "/previsao/BR");
        req3.setRemoteAddr(ip);
        MockHttpServletResponse res3 = new MockHttpServletResponse();
        MockFilterChain chain3 = new MockFilterChain();
        filter.doFilter(req3, res3, chain3);

        assertThat(res3.getStatus()).isEqualTo(429);
        assertThat(res3.getHeader("Retry-After")).isNotNull();
        assertThat(res3.getHeader("X-RateLimit-Limit")).isEqualTo("2");
        assertThat(res3.getHeader("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(res3.getContentType()).contains("application/json");

        String body = res3.getContentAsString();
        assertThat(body).contains("\"status\":429");
        assertThat(body).contains("\"success\":false");
        assertThat(body).contains("\"title\":\"Limite de requisições excedido. Tente novamente mais tarde.\"");
        assertThat(body).contains("\"data\":null");
        assertThat(chain3.getRequest()).isNull(); // Não deve ter prosseguido na cadeia
    }

    @Test
    @DisplayName("IPs diferentes possuem contadores isolados")
    void ipsDiferentes_saoIsolados() throws Exception {
        // IP A esgota suas 2 chamadas
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest reqA = new MockHttpServletRequest("GET", "/previsao/BR");
            reqA.setRemoteAddr("192.168.1.100");
            filter.doFilter(reqA, new MockHttpServletResponse(), new MockFilterChain());
        }

        // IP A é bloqueado na 3ª
        MockHttpServletRequest reqA3 = new MockHttpServletRequest("GET", "/previsao/BR");
        reqA3.setRemoteAddr("192.168.1.100");
        MockHttpServletResponse resA3 = new MockHttpServletResponse();
        filter.doFilter(reqA3, resA3, new MockFilterChain());
        assertThat(resA3.getStatus()).isEqualTo(429);

        // IP B faz a 1ª requisição e é aceito com sucesso
        MockHttpServletRequest reqB = new MockHttpServletRequest("GET", "/previsao/BR");
        reqB.setRemoteAddr("192.168.1.200");
        MockHttpServletResponse resB = new MockHttpServletResponse();
        MockFilterChain chainB = new MockFilterChain();
        filter.doFilter(reqB, resB, chainB);
        assertThat(resB.getStatus()).isEqualTo(200);
        assertThat(chainB.getRequest()).isNotNull();
    }

    @Test
    @DisplayName("Cabeçalho X-Forwarded-For forjado não burla o limite (vale o IP da conexão)")
    void xForwardedForForjado_naoBurlaLimite() throws Exception {
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/previsao/BR");
            req.setRemoteAddr("10.0.0.9");
            req.addHeader("X-Forwarded-For", "1.1.1." + i); // cliente tenta parecer outro IP
            filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
        }

        MockHttpServletRequest req3 = new MockHttpServletRequest("GET", "/previsao/BR");
        req3.setRemoteAddr("10.0.0.9");
        req3.addHeader("X-Forwarded-For", "9.9.9.9");
        MockHttpServletResponse res3 = new MockHttpServletResponse();
        filter.doFilter(req3, res3, new MockFilterChain());

        assertThat(res3.getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("/previsao tem perfil próprio: esgotá-lo não bloqueia os demais endpoints")
    void perfisIndependentesPorEndpoint() throws Exception {
        RateLimitFilter comPerfis = new RateLimitFilter(5, 60_000, 1, 60_000, true);
        String ip = "10.0.0.20";

        MockHttpServletResponse previsao1 = chamar(comPerfis, "/previsao/BR", ip);
        MockHttpServletResponse previsao2 = chamar(comPerfis, "/previsao/BR", ip);
        MockHttpServletResponse alertas = chamar(comPerfis, "/alertas", ip);

        assertThat(previsao1.getStatus()).isEqualTo(200);
        assertThat(previsao2.getStatus()).isEqualTo(429);
        assertThat(previsao2.getHeader("X-RateLimit-Limit")).isEqualTo("1");
        assertThat(alertas.getStatus()).isEqualTo(200);
        assertThat(alertas.getHeader("X-RateLimit-Limit")).isEqualTo("5");
    }

    private MockHttpServletResponse chamar(RateLimitFilter f, String caminho, String ip) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", caminho);
        req.setRemoteAddr(ip);
        MockHttpServletResponse res = new MockHttpServletResponse();
        f.doFilter(req, res, new MockFilterChain());
        return res;
    }

    @Test
    @DisplayName("Expiração da janela reinicia a contagem permitindo novas requisições")
    void expiracaoJanela_reiniciaContagem() throws Exception {
        String ip = "10.0.0.3";

        // Esgota limite de 2 chamadas
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/previsao/BR");
            req.setRemoteAddr(ip);
            filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
        }

        // Aguarda a janela de 200ms expirar
        Thread.sleep(250);

        // Nova requisição deve ser aceita
        MockHttpServletRequest reqNovo = new MockHttpServletRequest("GET", "/previsao/BR");
        reqNovo.setRemoteAddr(ip);
        MockHttpServletResponse resNovo = new MockHttpServletResponse();
        MockFilterChain chainNovo = new MockFilterChain();
        filter.doFilter(reqNovo, resNovo, chainNovo);

        assertThat(resNovo.getStatus()).isEqualTo(200);
        assertThat(chainNovo.getRequest()).isNotNull();
    }

    @Test
    @DisplayName("Rotas públicas de infraestrutura (ping, docs) não são filtradas")
    void rotasInfra_saoIgnoradas() {
        MockHttpServletRequest pingReq = new MockHttpServletRequest("GET", "/ping");
        pingReq.setServletPath("/ping");
        assertThat(filter.shouldNotFilter(pingReq)).isTrue();

        MockHttpServletRequest docsReq = new MockHttpServletRequest("GET", "/docs");
        docsReq.setServletPath("/docs");
        assertThat(filter.shouldNotFilter(docsReq)).isTrue();

        MockHttpServletRequest swaggerReq = new MockHttpServletRequest("GET", "/swagger-ui/index.html");
        swaggerReq.setServletPath("/swagger-ui/index.html");
        assertThat(filter.shouldNotFilter(swaggerReq)).isTrue();

        MockHttpServletRequest apiReq = new MockHttpServletRequest("GET", "/previsao/BR");
        apiReq.setServletPath("/previsao/BR");
        assertThat(filter.shouldNotFilter(apiReq)).isFalse();
    }

    @Test
    @DisplayName("Quando desabilitado, todas as requisições passam")
    void desabilitado_ignoraFiltro() throws Exception {
        RateLimitFilter desabilitado = new RateLimitFilter(1, 1000, false);
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/previsao/BR");
        req.setServletPath("/previsao/BR");

        assertThat(desabilitado.shouldNotFilter(req)).isTrue();
    }

    @Test
    @DisplayName("Usuário autenticado com limitador ativo respeita limite individual e global")
    void usuarioComLimitadorAtivo_respeitaLimiteIndividual() throws Exception {
        ClienteRepository repo = mock(ClienteRepository.class);
        Cliente cliente = new Cliente(10L, "alice", "Alice", "alice@test", Papel.USER);
        when(repo.findById(1L)).thenReturn(Optional.of(cliente));

        RateLimitFilter filtroDoisNiveis = new RateLimitFilter(
                10, 60_000, 10, 60_000,
                5, 60_000, 2, 60_000, true, repo);

        autenticarComo(1L, "alice", Papel.USER);

        assertThat(chamar(filtroDoisNiveis, "/alertas", "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(chamar(filtroDoisNiveis, "/alertas", "10.0.0.1").getStatus()).isEqualTo(200);

        MockHttpServletResponse bloqueada = chamar(filtroDoisNiveis, "/alertas", "10.0.0.1");
        assertThat(bloqueada.getStatus()).isEqualTo(429);
        assertThat(bloqueada.getHeader("X-RateLimit-Limit")).isEqualTo("2");
    }

    @Test
    @DisplayName("Usuário com limitador desativado ignora limite individual e fica limitado apenas pelo global")
    void usuarioComLimitadorDesativado_limitadoApenasGlobalmente() throws Exception {
        ClienteRepository repo = mock(ClienteRepository.class);
        Cliente cliente = new Cliente(20L, "vip", "VIP", "vip@test", Papel.USER);
        cliente.setLimitadorAtivo(false);
        when(repo.findById(2L)).thenReturn(Optional.of(cliente));

        // Limite por usuário = 1, limite global = 3
        RateLimitFilter filtroDoisNiveis = new RateLimitFilter(
                10, 60_000, 10, 60_000,
                3, 60_000, 1, 60_000, true, repo);

        autenticarComo(2L, "vip", Papel.USER);

        // Passa do limite individual (1) porque seu limitador específico está desativado
        assertThat(chamar(filtroDoisNiveis, "/alertas", "10.0.0.2").getStatus()).isEqualTo(200);
        assertThat(chamar(filtroDoisNiveis, "/alertas", "10.0.0.2").getStatus()).isEqualTo(200);
        assertThat(chamar(filtroDoisNiveis, "/alertas", "10.0.0.2").getStatus()).isEqualTo(200);

        // Na 4ª requisição, atinge o limite global (3)
        MockHttpServletResponse bloqueadaGlobal = chamar(filtroDoisNiveis, "/alertas", "10.0.0.2");
        assertThat(bloqueadaGlobal.getStatus()).isEqualTo(429);
        assertThat(bloqueadaGlobal.getHeader("X-RateLimit-Limit")).isEqualTo("3");
    }

    private void autenticarComo(Long id, String login, Papel papel) {
        var principal = new ClienteAutenticado(id, login, Instant.now().plusSeconds(600), papel);
        var auth = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + papel.name())));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
