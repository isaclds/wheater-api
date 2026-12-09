package ifsc.edu.lll.security;

import ifsc.edu.lll.model.Cliente;
import ifsc.edu.lll.repository.ClienteRepository;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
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
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Filtro de limitação de taxa (Rate Limiting) com suporte a dois níveis:
 * <ol>
 *   <li><b>Nível 1 — Global</b>: balde único compartilhado por todas as requisições ao backend
 *       indistintamente, protegendo o serviço como um todo.</li>
 *   <li><b>Nível 2 — Por usuário (ou por IP para anônimos)</b>: balde específico para cada usuário
 *       autenticado (plano de negócio). Pode ser desativado individualmente por um administrador
 *       via {@code DELETE /usuarios/{nomeusuario}/limitador}, fazendo com que o usuário passe a ser
 *       limitado exclusivamente pelo limitador global.</li>
 * </ol>
 */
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
    private final Perfil global;
    private final Perfil usuario;
    private final boolean habilitado;
    private final ClienteRepository clienteRepository;

    // Balde único compartilhado entre todas as requisições (Nível 1 — Global)
    private final Balde baldeGlobal;

    // Baldes por (perfil + IP) para requisições não autenticadas
    private final ConcurrentHashMap<String, Balde> baldesIp = new ConcurrentHashMap<>();

    // Baldes por login de usuário autenticado (Nível 2 — Por usuário)
    private final ConcurrentHashMap<String, Balde> baldesUsuario = new ConcurrentHashMap<>();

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
        this(limite, janelaMs, previsaoLimite, previsaoJanelaMs,
                0, janelaMs, limite, janelaMs, habilitado, null);
    }

    /**
     * Construtor completo com suporte aos dois níveis (global e por usuário).
     *
     * @param globalLimite       limite compartilhado por todo o backend (0 ou menor desabilita o balde único global)
     * @param globalJanelaMs     janela em ms do limitador global
     * @param usuarioLimite      limite individual por usuário autenticado
     * @param usuarioJanelaMs    janela em ms do limitador por usuário
     * @param clienteRepository  repositório usado para consultar se o limitador do usuário está ativo
     */
    public RateLimitFilter(int limite, long janelaMs,
                           int previsaoLimite, long previsaoJanelaMs,
                           int globalLimite, long globalJanelaMs,
                           int usuarioLimite, long usuarioJanelaMs,
                           boolean habilitado,
                           ClienteRepository clienteRepository) {
        this.padrao = new Perfil("padrao", limite, janelaMs);
        this.previsao = new Perfil("previsao", previsaoLimite, previsaoJanelaMs);
        this.global = globalLimite > 0 ? new Perfil("global", globalLimite, globalJanelaMs) : null;
        this.usuario = new Perfil("usuario", usuarioLimite, usuarioJanelaMs);
        this.habilitado = habilitado;
        this.clienteRepository = clienteRepository;
        this.baldeGlobal = this.global != null ? novoBalde(this.global) : null;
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

        // ── Nível 1: Limitador Global (vale para todos os acessos indistintamente) ──
        ConsumptionProbe probeGlobal = null;
        if (baldeGlobal != null) {
            probeGlobal = baldeGlobal.bucket().tryConsumeAndReturnRemaining(1);
            if (!probeGlobal.isConsumed()) {
                log.warn("Rate limit global excedido. Limite: {} req / {}ms", global.limite(), global.janelaMs());
                responder429(response, global, probeGlobal);
                return;
            }
        }

        // ── Nível 2: Limitador por Usuário (se autenticado) ou por IP (se anônimo) ──
        Optional<ClienteAutenticado> autenticadoOpt = extrairUsuarioAutenticado();
        if (autenticadoOpt.isPresent()) {
            ClienteAutenticado autenticado = autenticadoOpt.get();
            String login = autenticado.email();

            // Se o limitador específico do usuário estiver desativado, ignora o nível 2
            // e mantém apenas o cabeçalho informativo do limitador global.
            if (!isLimitadorUsuarioAtivo(autenticado)) {
                if (global != null && probeGlobal != null) {
                    response.setHeader("X-RateLimit-Limit", String.valueOf(global.limite()));
                    response.setHeader("X-RateLimit-Remaining", String.valueOf(probeGlobal.getRemainingTokens()));
                }
                filterChain.doFilter(request, response);
                return;
            }

            if (baldesUsuario.size() > LIMPEZA_THRESHOLD) {
                limparOciosos(baldesUsuario);
            }

            Balde baldeUser = baldesUsuario.computeIfAbsent(login, k -> novoBalde(usuario));
            ConsumptionProbe probeUser = baldeUser.bucket().tryConsumeAndReturnRemaining(1);
            response.setHeader("X-RateLimit-Limit", String.valueOf(usuario.limite()));

            if (probeUser.isConsumed()) {
                response.setHeader("X-RateLimit-Remaining", String.valueOf(probeUser.getRemainingTokens()));
                filterChain.doFilter(request, response);
                return;
            }

            log.warn("Rate limit excedido para o usuário: {}. Limite: {} req / {}ms",
                    login, usuario.limite(), usuario.janelaMs());
            responder429(response, usuario, probeUser);
            return;
        }

        // Fluxo para requisições anônimas: limita por IP + perfil de endpoint
        String ip = extrairIp(request);
        Perfil perfil = request.getRequestURI().startsWith("/previsao") ? previsao : padrao;

        if (baldesIp.size() > LIMPEZA_THRESHOLD) {
            limparOciosos(baldesIp);
        }

        Balde baldeIp = baldesIp.computeIfAbsent(perfil.nome() + "|" + ip, k -> novoBalde(perfil));
        ConsumptionProbe probeIp = baldeIp.bucket().tryConsumeAndReturnRemaining(1);

        response.setHeader("X-RateLimit-Limit", String.valueOf(perfil.limite()));

        if (probeIp.isConsumed()) {
            response.setHeader("X-RateLimit-Remaining", String.valueOf(probeIp.getRemainingTokens()));
            filterChain.doFilter(request, response);
            return;
        }

        log.warn("Rate limit excedido para o IP: {} (perfil {}). Limite: {} req / {}ms",
                ip, perfil.nome(), perfil.limite(), perfil.janelaMs());
        responder429(response, perfil, probeIp);
    }

    /**
     * Lê o principal {@link ClienteAutenticado} preenchido previamente pelo {@link JwtAuthenticationFilter}.
     */
    private Optional<ClienteAutenticado> extrairUsuarioAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof ClienteAutenticado cliente) {
            return Optional.of(cliente);
        }
        return Optional.empty();
    }

    /**
     * Verifica no banco se o limitador individual do usuário está ativo.
     * Caso o usuário não esteja cadastrado no banco (ex.: token sintético em testes), assume {@code true}.
     */
    private boolean isLimitadorUsuarioAtivo(ClienteAutenticado autenticado) {
        if (clienteRepository == null) {
            return true;
        }
        Optional<Cliente> cliente = autenticado.id() != null
                ? clienteRepository.findById(autenticado.id())
                : Optional.empty();
        if (cliente.isEmpty() && autenticado.email() != null) {
            cliente = clienteRepository.findByLoginIgnoreCase(autenticado.email());
        }
        return cliente.map(Cliente::isLimitadorAtivo).orElse(true);
    }

    private void responder429(HttpServletResponse response, Perfil perfil, ConsumptionProbe probe) throws IOException {
        long segundos = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
        response.setHeader("Retry-After", String.valueOf(segundos));
        response.setHeader("X-RateLimit-Limit", String.valueOf(perfil.limite()));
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

    private void limparOciosos(ConcurrentHashMap<String, Balde> mapa) {
        mapa.entrySet().removeIf(e -> e.getValue().bucket().getAvailableTokens() >= e.getValue().capacidade());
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
        baldesIp.clear();
        baldesUsuario.clear();
    }
}
