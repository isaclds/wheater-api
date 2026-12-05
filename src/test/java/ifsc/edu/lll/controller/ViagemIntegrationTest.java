package ifsc.edu.lll.controller;

import ifsc.edu.lll.dto.shared.Coordenadas;
import ifsc.edu.lll.dto.shared.DadosClimaticos;
import ifsc.edu.lll.service.ForecastClimaService;
import ifsc.edu.lll.service.GeocodingCoordenadasService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "jwt.secret=segredo-muito-seguro-com-mais-de-32-bytes-para-os-testes",
        "jwt.expiration-minutes=30",
        "rate-limit.limit=200"
})
@DisplayName("ViagemController — testes de integração para planejamento de viagem")
class ViagemIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GeocodingCoordenadasService geocodingCoordenadasService;

    @MockitoBean
    private ForecastClimaService forecastClimaService;

    @Test
    @DisplayName("Deve retornar 200 com previsão de todas as paradas sem exigir autenticação")
    void devePlanejarViagemSemAutenticacao() throws Exception {
        LocalDate inicio = LocalDate.now();
        LocalDate fim = inicio.plusDays(1);
        Coordenadas coords = new Coordenadas(-27.59, -48.54);

        DadosClimaticos dia1 = new DadosClimaticos(
                inicio, 22.5, 27.0, 18.0, 0.0, 74.0, 4.5, "CEU_LIMPO", "OPEN_METEO");
        DadosClimaticos dia2 = new DadosClimaticos(
                fim, 23.0, 28.0, 19.0, 1.0, 76.0, 5.0, "NUBLADO", "OPEN_METEO");

        when(geocodingCoordenadasService.buscaCoordenadas("Florianópolis", "Brasil"))
                .thenReturn(coords);
        when(forecastClimaService.buscaPrevisao(coords, 2))
                .thenReturn(List.of(dia1, dia2));

        String json = """
                {
                    "paradas": [
                        {
                            "pais": "Brasil",
                            "cidade": "Florianópolis",
                            "dataInicio": "%s",
                            "dataFim": "%s"
                        }
                    ]
                }
                """.formatted(inicio, fim);

        mockMvc.perform(post("/previsao/viagem")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.paradas", hasSize(1)))
                .andExpect(jsonPath("$.data.paradas[0].pais").value("Brasil"))
                .andExpect(jsonPath("$.data.paradas[0].cidade").value("Florianópolis"))
                .andExpect(jsonPath("$.data.paradas[0].dias", hasSize(2)))
                .andExpect(jsonPath("$.data.paradas[0].dias[0].condicaoClima").value("CEU_LIMPO"));
    }

    @Test
    @DisplayName("Deve retornar 422 quando roteiro estiver vazio ou com período inválido")
    void deveRetornar422ParaRoteiroInvalido() throws Exception {
        mockMvc.perform(post("/previsao/viagem")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paradas": []}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.title").value("Dados inválidos"));

        LocalDate hoje = LocalDate.now();
        String periodoInvertido = """
                {
                    "paradas": [
                        {
                            "pais": "Brasil",
                            "cidade": "Curitiba",
                            "dataInicio": "%s",
                            "dataFim": "%s"
                        }
                    ]
                }
                """.formatted(hoje.plusDays(2), hoje);

        mockMvc.perform(post("/previsao/viagem")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(periodoInvertido))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.data", containsString("dataFim")));
    }

    @Test
    @DisplayName("Deve retornar 404 quando provedor não encontrar localidade ou período")
    void deveRetornar404QuandoPrevisaoIndisponivel() throws Exception {
        LocalDate hoje = LocalDate.now();
        when(geocodingCoordenadasService.buscaCoordenadas("CidadeInexistente", "Brasil"))
                .thenThrow(new IllegalArgumentException("Cidade não encontrada"));

        String json = """
                {
                    "paradas": [
                        {
                            "pais": "Brasil",
                            "cidade": "CidadeInexistente",
                            "dataInicio": "%s",
                            "dataFim": "%s"
                        }
                    ]
                }
                """.formatted(hoje, hoje);

        mockMvc.perform(post("/previsao/viagem")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.data").value("Cidade não encontrada"));
    }

    @Test
    @DisplayName("OpenAPI /docs-json deve expor a rota POST /previsao/viagem")
    void openapiDeveDocumentarRotaDeViagem() throws Exception {
        mockMvc.perform(get("/docs-json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/previsao/viagem'].post").exists())
                .andExpect(jsonPath("$.paths['/previsao/viagem'].post.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/previsao/viagem'].post.responses['422']").exists())
                .andExpect(jsonPath("$.paths['/previsao/viagem'].post.responses['429']").exists());
    }
}
