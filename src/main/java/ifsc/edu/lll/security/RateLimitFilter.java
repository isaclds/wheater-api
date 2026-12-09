package ifsc.edu.lll.security;

import com.nimbusds.jose.proc.SecurityContext;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private static final int DEFAULT_LIMITE = 100;
    private static final long DEFAULT_JANELA_MS = 60_000;
    private static final int LIMPEZA_THRESHOLD = 500;
    private static final String TITULO_429 = "Limite de requisições excedido. Tente novamente mais tarde.";

    private record Perfil(String nome, int limite, long janelaMs) {}

    private record Balde(Bucket bucket, int capacidade) {}

    private final Perfil padrao;
    private final Perfil previsao;
    private final boolean habilitado;

    // um balde por (perfil + IP de origem)
    private final ConcurrentHashMap<String, Balde> baldes = new ConcurrentHashMap<>();

    public RateLimitFilter() {
        this(DEFAULT_LIMITE, DEFAULT_JANELA_MS, true);
    }

    public RateLimitFilter(int limite, long janelaMs) {
        this(limite, janelaMs, true);
    }

    public RateLimitFilter(int limite, long janelaMs, boolean habilitado) {
        this(limite, janelaMs, limite, janelaMs, habilitado);
    }

    public RateLimitFilter(int limite, long janelaMs, int previsaoLimite, long previsaoJanelaMs,
                           boolean habilitado) {
        this.padrao = new Perfil("padrao", limite, janelaMs);
        this.previsao = new Perfil("previsao", previsaoLimite, previsaoJanelaMs);
        this.habilitado = habilitado;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!habilitado) {
            return true;
        }
        String uri = request.getRequestURI();
        String path = request.getServletPath();
        return isRotaIgnorada(uri) || isRotaIgnorada(path);
    }

    private boolean isRotaIgnorada(String path) {
        if (path == null) {
            return false;
        }
        return "/ping".equals(path)
                || path.startsWith("/docs")
                || path.startsWith("/docs-json")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/swagger-ui");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String ip = extrairIp(request);
        Perfil perfil = request.getRequestURI().startsWith("/previsao") ? previsao : padrao;

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        String login = auth.getName();

        if (baldes.size() > LIMPEZA_THRESHOLD) {
            limparOciosos();
        }

        Balde balde = baldes.computeIfAbsent(perfil.nome() + "|" + ip, k -> novoBalde(perfil));
        ConsumptionProbe probe = balde.bucket().tryConsumeAndReturnRemaining(1);

        response.setHeader("X-RateLimit-Limit", String.valueOf(perfil.limite()));

        if (probe.isConsumed()) {
            response.setHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));
            filterChain.doFilter(request, response);
            return;
        }

        long segundos = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
        log.warn("Rate limit excedido para o IP: {} (perfil {}). Limite: {} req / {}ms",
                ip, perfil.nome(), perfil.limite(), perfil.janelaMs());

        response.setHeader("Retry-After", String.valueOf(segundos));
        response.setHeader("X-RateLimit-Remaining", "0");
        RespostaJson.erro(response, 429, TITULO_429);
    }

    private Balde novoBalde(Perfil p) {
        Bucket bucket = Bucket.builder()
                .addLimit(limit -> limit.capacity(p.limite())
                        .refillGreedy(p.limite(), Duration.ofMillis(p.janelaMs())))
                .build();
        return new Balde(bucket, p.limite());
    }

    private void limparOciosos() {
        baldes.entrySet().removeIf(e -> e.getValue().bucket().getAvailableTokens() >= e.getValue().capacidade());
    }
    private String extrairIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr != null ? remoteAddr : "desconhecido";
    }

    int getLimite() {
        return padrao.limite();
    }

    long getJanelaMs() {
        return padrao.janelaMs();
    }

    boolean isHabilitado() {
        return habilitado;
    }

    void reset() {
        baldes.clear();
    }
}