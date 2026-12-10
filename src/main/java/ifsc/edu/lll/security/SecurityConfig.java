package ifsc.edu.lll.security;

import ifsc.edu.lll.repository.ClienteRepository;
import ifsc.edu.lll.repository.LogAcessoRepository;
import ifsc.edu.lll.service.LogPrevisaoService;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final int rateLimit;
    private final long rateLimitJanelaMs;
    private final int rateLimitPrevisao;
    private final long rateLimitPrevisaoJanelaMs;
    private final int rateLimitGlobal;
    private final long rateLimitGlobalJanelaMs;
    private final int rateLimitUsuario;
    private final long rateLimitUsuarioJanelaMs;
    private final boolean rateLimitHabilitado;

    public SecurityConfig(
            @Value("${rate-limit.limit:100}") int rateLimit,
            @Value("${rate-limit.window-seconds:60}") long rateLimitWindowSeconds,
            @Value("${rate-limit.previsao.limit:${rate-limit.limit:100}}") int rateLimitPrevisao,
            @Value("${rate-limit.previsao.window-seconds:${rate-limit.window-seconds:60}}") long rateLimitPrevisaoWindowSeconds,
            @Value("${rate-limit.global.limit:500}") int rateLimitGlobal,
            @Value("${rate-limit.global.window-seconds:60}") long rateLimitGlobalWindowSeconds,
            @Value("${rate-limit.usuario.limit:${rate-limit.limit:100}}") int rateLimitUsuario,
            @Value("${rate-limit.usuario.window-seconds:${rate-limit.window-seconds:60}}") long rateLimitUsuarioWindowSeconds,
            @Value("${rate-limit.enabled:true}") boolean rateLimitHabilitado) {
        this.rateLimit = rateLimit;
        this.rateLimitJanelaMs = rateLimitWindowSeconds * 1000;
        this.rateLimitPrevisao = rateLimitPrevisao;
        this.rateLimitPrevisaoJanelaMs = rateLimitPrevisaoWindowSeconds * 1000;
        this.rateLimitGlobal = rateLimitGlobal;
        this.rateLimitGlobalJanelaMs = rateLimitGlobalWindowSeconds * 1000;
        this.rateLimitUsuario = rateLimitUsuario;
        this.rateLimitUsuarioJanelaMs = rateLimitUsuarioWindowSeconds * 1000;
        this.rateLimitHabilitado = rateLimitHabilitado;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           JwtService jwtService,
                                           ClienteRepository clienteRepository,
                                           LogAcessoRepository logAcessoRepository,
                                           LogPrevisaoService logPrevisaoService,
                                           OAuth2LoginSuccessHandler oauth2SuccessHandler,
                                           RestAuthenticationEntryPoint entryPoint,
                                           RestAccessDeniedHandler deniedHandler) throws Exception {
        var rateLimitFilter = new RateLimitFilter(
                rateLimit, rateLimitJanelaMs,
                rateLimitPrevisao, rateLimitPrevisaoJanelaMs,
                rateLimitGlobal, rateLimitGlobalJanelaMs,
                rateLimitUsuario, rateLimitUsuarioJanelaMs,
                rateLimitHabilitado,
                clienteRepository);
        var jwtAuthFilter = new JwtAuthenticationFilter(jwtService);
        var logAcessoFilter = new LogAcessoFilter(logAcessoRepository, logPrevisaoService);

        http
                .csrf(csrf -> csrf.disable())
                // A API em si é stateless (JWT). A sessão só é criada durante o fluxo
                // OAuth2, para guardar o "state", e é invalidada no sucesso do login.
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/previsao/**", "/ping").permitAll()
                        .requestMatchers(HttpMethod.POST, "/previsao/viagem").permitAll()
                        .requestMatchers("/docs", "/docs/**", "/docs-json", "/docs-json/**",
                                "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/admin/**", "/usuarios/*/limitador").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2Login(o -> o.successHandler(oauth2SuccessHandler))
                // JwtAuthenticationFilter precisa executar antes do RateLimitFilter para que o
                // limitador de nível 2 consiga identificar o usuário autenticado no SecurityContextHolder.
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(rateLimitFilter, JwtAuthenticationFilter.class)
                .addFilterBefore(logAcessoFilter, JwtAuthenticationFilter.class);
        return http.build();
    }
}