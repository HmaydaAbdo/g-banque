package staport.finance.gBanque.droitConstate.service;

import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.droitConstate.dtos.request.DroitConstateRequestDto;
import staport.finance.gBanque.droitConstate.dtos.request.DroitConstateSearchDto;
import staport.finance.gBanque.droitConstate.dtos.response.DroitConstateResponseDto;

/**
 * Contrat de service pour le module Droit Constaté.
 *
 * <p>Le contrôleur, et tout autre module consommateur, injectent uniquement cette interface
 * (DIP) — {@code DroitConstateServiceImpl} n'est jamais référencée depuis l'extérieur du module
 * (architecture.md, "Encapsulation des domaines").
 */
public interface IDroitConstateService {

    DroitConstateResponseDto createDroitConstate(DroitConstateRequestDto requestDTO) throws Exception;

    DroitConstateResponseDto updateDroitConstate(Long id, DroitConstateRequestDto requestDTO) throws Exception;

    void deleteDroitConstate(Long id);

    DroitConstateResponseDto findById(Long id);

    Page<DroitConstateResponseDto> findAll(DroitConstateSearchDto searchDTO, Pageable pageable);

    /** Exporte tous les droits constatés filtrés (sans pagination) avec les colonnes demandées ({@code null} : toutes). */
    byte[] exporter(DroitConstateSearchDto searchDTO, FormatExport format, List<String> colonnes);

    byte[] exportGlobalPdf();

    /** Opérations d'un marché, prêtes pour l'impression d'un état par marché (dossier PDF du marché). */
    List<EtatParMarchePdfService.Ligne> lignesEtatMarche(Long marcheId);
}
