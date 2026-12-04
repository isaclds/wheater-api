package ifsc.edu.lll.service;

import ifsc.edu.lll.dto.shared.Coordenadas;
import ifsc.edu.lll.dto.shared.DadosClimaticos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("PrevisaoService — consultas por cidade em paralelo")
class PrevisaoServiceConcorrenciaTest {

    private static final List<String> CIDADES = List.of("A", "B", "C", "D", "E");

    private GeocodingCoordenadasService geocoding;
    private ForecastClimaService forecast;
    private PrevisaoService service;
    private ThreadPoolTaskExecutor pool;
    private final LocalDate hoje = LocalDate.now();

    @BeforeEach
    void setUp() {
        geocoding = mock(GeocodingCoordenadasService.class);
        forecast = mock(ForecastClimaService.class);
        LocalidadesReferencia localidades = mock(LocalidadesReferencia.class);
        when(localidades.cidadesDoPais("Brasil")).thenReturn(CIDADES);

        // cada geocoding "demora" 200 ms, como uma chamada HTTP bloqueante
        when(geocoding.buscaCoordenadas(anyString(), eq("Brasil"))).thenAnswer(inv -> {
            Thread.sleep(200);
            return new Coordenadas(CIDADES.indexOf(inv.<String>getArgument(0)), 0);
        });
        when(forecast.buscaPrevisao(any(Coordenadas.class), anyInt())).thenAnswer(inv -> {
            Coordenadas c = inv.getArgument(0);
            return List.of(new DadosClimaticos(hoje, c.latitude(), null, null, null, null, null,
                    "CEU_LIMPO", "OPEN_METEO"));
        });

        service = new PrevisaoService(geocoding, forecast, mock(NasaClimaService.class), localidades);
        pool = new ThreadPoolTaskExecutor();
        pool.setCorePoolSize(5);
        pool.setMaxPoolSize(5);
        pool.initialize();
        service.setExecutor(pool);
    }

    @AfterEach
    void tearDown() {
        pool.shutdown();
    }

    @Test
    @DisplayName("5 cidades de 200 ms levam bem menos que 1 s (sequencial) e mantêm a ordem")
    void consultaEmParaleloMantemOrdem() {
        long inicio = System.nanoTime();
        List<DadosClimaticos> resultado = service.buscaPrevisaoPorPais("Brasil", hoje);
        long ms = (System.nanoTime() - inicio) / 1_000_000;

        assertThat(resultado).extracting(DadosClimaticos::temperaturaMedia)
                .containsExactly(0.0, 1.0, 2.0, 3.0, 4.0);
        assertThat(ms).isLessThan(700);
    }

    @Test
    @DisplayName("Falha em uma cidade propaga a exceção original, sem o embrulho do CompletableFuture")
    void falhaPropagaExcecaoOriginal() {
        when(forecast.buscaPrevisao(any(Coordenadas.class), anyInt()))
                .thenThrow(new IllegalArgumentException("Previsão indisponível"));

        assertThatThrownBy(() -> service.buscaPrevisaoPorPais("Brasil", hoje))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Previsão indisponível");
    }
}