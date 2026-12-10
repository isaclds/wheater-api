package ifsc.edu.lll.security;

import ifsc.edu.lll.model.LogAcesso;
import ifsc.edu.lll.repository.LogAcessoRepository;
import ifsc.edu.lll.service.LogPrevisaoService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

public class LogAcessoFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LogAcessoFilter.class);

    private final LogAcessoRepository repo;
    private final LogPrevisaoService logPrevisao;

    public LogAcessoFilter(LogAcessoRepository repo, LogPrevisaoService logPrevisao) {
        this.logPrevisao = logPrevisao;
        this.repo = repo;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.startsWith("/docs") || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs") || path.startsWith("/h2-console");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } finally {
            registrar(request, response);
        }
    }

    private void registrar(HttpServletRequest request, HttpServletResponse response) {
        try {
            Long clienteId = null;
            String usuario = null;
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof ClienteAutenticado c) {
                clienteId = c.id();
                usuario = c.email();
            }

            if (response.getStatus() == 200 && usuario != null) {
                String local = extrairLocalPrevisao(request);
                if (local != null && !local.isBlank()) {
                    logPrevisao.registrar(usuario, local, Instant.now());
                }
            }

            repo.save(new LogAcesso(clienteId, usuario, request.getMethod(),
                    request.getRequestURI(), response.getStatus(), Instant.now()));
        } catch (RuntimeException e) {
            log.warn("Não foi possível registrar o log de acesso: {}", e.getMessage());
        }
    }

    private String extrairLocalPrevisao(HttpServletRequest request) {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return null;
        }
        String uri = request.getRequestURI();
        if (uri == null || !uri.startsWith("/previsao/")) {
            return null;
        }
        String restante = uri.substring("/previsao/".length());
        while (restante.endsWith("/")) {
            restante = restante.substring(0, restante.length() - 1);
        }
        if (restante.isBlank() || restante.equalsIgnoreCase("viagem")) {
            return null;
        }
        int ultimaBarra = restante.lastIndexOf('/');
        String segmento = ultimaBarra >= 0 ? restante.substring(ultimaBarra + 1) : restante;
        return UriUtils.decode(segmento, StandardCharsets.UTF_8).trim();
    }
}