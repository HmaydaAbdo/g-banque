package staport.finance.gBanque.restitution.service;

import java.util.List;
import staport.finance.gBanque.reports.export.FormatExport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.restitution.dtos.RestitutionRequestDto;
import staport.finance.gBanque.restitution.dtos.RestitutionResponseDto;
import staport.finance.gBanque.restitution.dtos.RestitutionSearchDto;

/**
 * Contrat de service pour le module Restitution.
 *
 * <p>Le contrôleur, et tout autre module consommateur, injectent uniquement cette interface
 * (DIP). La classe concrète {@link RestitutionServiceImpl} n'est jamais référencée depuis
 * l'extérieur du module — voir {@code architecture.md}, "Encapsulation des domaines".
 */
public interface IRestitutionService {

    RestitutionResponseDto createRestitution(RestitutionRequestDto requestDto);

    RestitutionResponseDto getById(Long id);

    Page<RestitutionResponseDto> searchRestitutions(RestitutionSearchDto searchDto, Pageable pageable);

    RestitutionResponseDto updateRestitution(Long id, RestitutionRequestDto requestDto);

    void deleteRestitution(Long id);

    /** Export PDF ou Excel de la liste filtrée, avec les colonnes demandées ({@code null} : toutes). */
    byte[] exporter(RestitutionSearchDto searchDto, FormatExport format, List<String> colonnes);
}
