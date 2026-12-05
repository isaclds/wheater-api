package ifsc.edu.lll.service;

import ifsc.edu.lll.dto.shared.DadosClimaticos;
import ifsc.edu.lll.dto.viagem.ParadaRequestDTO;
import ifsc.edu.lll.dto.viagem.ParadaResponseDTO;
import ifsc.edu.lll.dto.viagem.ViagemRequestDTO;
import ifsc.edu.lll.dto.viagem.ViagemResponseDTO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Orquestra o planejamento climático de um roteiro de viagem com múltiplas paradas.
 */
@Service
public class ViagemService {

    private final PrevisaoService previsaoService;

    public ViagemService(PrevisaoService previsaoService) {
        this.previsaoService = previsaoService;
    }

    /**
     * Consulta a previsão diária de cada parada do roteiro na ordem informada.
     */
    public ViagemResponseDTO planejar(ViagemRequestDTO request) {
        List<ParadaResponseDTO> paradas = request.paradas().stream()
                .map(this::buscarParada)
                .toList();
        return new ViagemResponseDTO(paradas);
    }

    private ParadaResponseDTO buscarParada(ParadaRequestDTO parada) {
        List<DadosClimaticos> dias = previsaoService.buscaPrevisaoPorPeriodo(
                parada.pais(),
                parada.cidade(),
                parada.dataInicio(),
                parada.dataFim());
        return new ParadaResponseDTO(
                parada.pais(),
                parada.cidade(),
                parada.dataInicio(),
                parada.dataFim(),
                dias);
    }
}
