package ifsc.edu.lll.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
public class ConcorrenciaConfig {

    /**
     * Pool limitado para as consultas por cidade. O limite protege as APIs externas
     * (Open-Meteo, NASA) de rajadas e evita criar threads sem controle.
     * Se a fila encher, a própria thread da requisição executa a tarefa (CallerRuns).
     */
    @Bean(name = "previsaoExecutor")
    public Executor previsaoExecutor(@Value("${previsao.concorrencia:8}") int threads,
                                     @Value("${previsao.fila:500}") int fila) {
        ThreadPoolTaskExecutor pool = new ThreadPoolTaskExecutor();
        pool.setCorePoolSize(threads);
        pool.setMaxPoolSize(threads);
        pool.setQueueCapacity(fila);
        pool.setThreadNamePrefix("previsao-");
        pool.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        pool.setWaitForTasksToCompleteOnShutdown(true);
        pool.setAwaitTerminationSeconds(10);
        return pool;
    }
}