package ifsc.edu.lll.security;

import ifsc.edu.lll.model.Cliente;
import ifsc.edu.lll.model.Papel;
import ifsc.edu.lll.repository.ClienteRepository;
import ifsc.edu.lll.service.LogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(OAuth2LoginSuccessHandler.class);

    private final ClienteRepository repo;
    private final JwtService jwt;
    private final Set<String> admins;
    private final LogService service;

    public OAuth2LoginSuccessHandler(ClienteRepository repo, LogService service, JwtService jwt,
                                     @Value("${app.admins:}") String admins) {
        this.repo = repo;
        this.jwt = jwt;
        this.service = service;
        this.admins = Arrays.stream(admins.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());

    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        OAuth2User usuario = (OAuth2User) authentication.getPrincipal();

        Long githubId = ((Number) usuario.getAttribute("id")).longValue();
        String login = usuario.getAttribute("login");
        String nomeGithub = usuario.getAttribute("name");
        String nome = (nomeGithub == null || nomeGithub.isBlank()) ? login : nomeGithub;
        String email = usuario.getAttribute("email");
        Papel papel = admins.contains(login.toLowerCase(Locale.ROOT)) ? Papel.ADMIN : Papel.USER;

        Cliente cliente = repo.findByGithubId(githubId)
                .map(c -> {
                    c.atualizarPerfil(login, nome, email, papel);
                    return c;
                })
                .orElseGet(() -> new Cliente(githubId, login, nome, email, papel));
        cliente = repo.save(cliente);

        log.info("Login OAuth2 realizado: clienteId={}, login={}, papel={}", cliente.getId(), login, papel);

        // Insere no log
        service.logga(cliente.getId(), login, new Date(), Instant.now());

        String token = jwt.gerar(cliente.getId(), login, papel);

        HttpSession sessao = request.getSession(false);
        if (sessao != null) {
            sessao.invalidate();
        }
        SecurityContextHolder.clearContext();

        response.setStatus(200);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":200,\"success\":true,\"title\":\"OK\",\"data\":{"
                + "\"accessToken\":\"" + token + "\",\"tokenType\":\"Bearer\","
                + "\"expiresIn\":" + jwt.getExpiracaoSegundos() + "}}");
    }
}