package staport.finance.gBanque.decomptes.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.decomptes.dtos.request.DecompteRequestDto;
import staport.finance.gBanque.decomptes.dtos.request.DecompteSearchDto;
import staport.finance.gBanque.decomptes.dtos.response.DecompteResponseDto;
import staport.finance.gBanque.reports.export.FormatExport;

import java.util.List;

/**
 * Contrat de service pour le module Décompte.
 *
 * <p>Le contrôleur, et tout autre module consommateur, injectent uniquement cette interface
 * (DIP) — {@code DecompteServiceImpl} n'est jamais référencée depuis l'extérieur du module
 * (architecture.md, "Encapsulation des domaines").
 */
public interface IDecompteService {

    DecompteResponseDto createDecompte(DecompteRequestDto requestDTO);

    DecompteResponseDto updateDecompte(Long id, DecompteRequestDto requestDTO);

    void deleteDecompte(Long id);

    DecompteResponseDto findById(Long id);

    Page<DecompteResponseDto> findAll(DecompteSearchDto searchDTO, Pageable pageable);

    /** Exporte tous les décomptes filtrés (sans pagination) avec les colonnes demandées ({@code null} : toutes). */
    byte[] exporter(DecompteSearchDto searchDTO, FormatExport format, List<String> colonnes);
}
