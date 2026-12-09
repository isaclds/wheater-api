package ifsc.edu.lll.service;

import ifsc.edu.lll.dto.shared.DadosClimaticos;
import ifsc.edu.lll.dto.viagem.ParadaRequestDTO;
import ifsc.edu.lll.dto.viagem.ViagemRequestDTO;
import ifsc.edu.lll.dto.viagem.ViagemResponseDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ViagemService — planejamento climático de roteiros")
class ViagemServiceTest {

    @Mock
    private PrevisaoService previsaoService;

    @InjectMocks
    private ViagemService viagemService;

    @Test
    @DisplayName("Deve consultar previsão por período para cada parada mantendo a ordem")
    void devePlanejarRoteiroComMultiplasParadasNaOrdem() {
        LocalDate hoje = LocalDate.now();
        LocalDate amanha = hoje.plusDays(1);
        LocalDate depois = hoje.plusDays(2);

        DadosClimaticos diaFloripa = new DadosClimaticos(
                hoje, 22.0, 26.0, 18.0, 0.0, 75.0, 4.0, "CEU_LIMPO", "OPEN_METEO");
        DadosClimaticos diaCuritiba = new DadosClimaticos(
                amanha, 16.0, 20.0, 12.0, 3.0, 80.0, 5.0, "CHUVA_LEVE", "OPEN_METEO");

        when(previsaoService.buscaPrevisaoPorPeriodo("Brasil", "Florianópolis", hoje, amanha))
                .thenReturn(List.of(diaFloripa));
        when(previsaoService.buscaPrevisaoPorPeriodo("Brasil", "Curitiba", amanha, depois))
                .thenReturn(List.of(diaCuritiba));

        ViagemRequestDTO request = new ViagemRequestDTO(List.of(
                new ParadaRequestDTO("Brasil", "Florianópolis", hoje, amanha),
                new ParadaRequestDTO("Brasil", "Curitiba", amanha, depois)
        ));

        ViagemResponseDTO response = viagemService.planejar(request);

        assertThat(response.paradas()).hasSize(2);
        assertThat(response.paradas().get(0).cidade()).isEqualTo("Florianópolis");
        assertThat(response.paradas().get(0).dias()).containsExactly(diaFloripa);
        assertThat(response.paradas().get(1).cidade()).isEqualTo("Curitiba");
        assertThat(response.paradas().get(1).dias()).containsExactly(diaCuritiba);

        verify(previsaoService).buscaPrevisaoPorPeriodo("Brasil", "Florianópolis", hoje, amanha);
        verify(previsaoService).buscaPrevisaoPorPeriodo("Brasil", "Curitiba", amanha, depois);
    }
}
