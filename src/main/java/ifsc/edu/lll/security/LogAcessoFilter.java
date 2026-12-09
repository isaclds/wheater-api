package ifsc.edu.lll.security;

import ifsc.edu.lll.model.LogAcesso;
import ifsc.edu.lll.repository.LogAcessoRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

public class LogAcessoFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LogAcessoFilter.class);

    private final LogAcessoRepository repo;

    public LogAcessoFilter(LogAcessoRepository repo) {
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
            repo.save(new LogAcesso(clienteId, usuario, request.getMethod(),
                    request.getRequestURI(), response.getStatus(), Instant.now()));

//            if (request.getRequestURI() == "/login")
        } catch (RuntimeException e) {
            log.warn("Não foi possível registrar o log de acesso: {}", e.getMessage());
        }
    }
}