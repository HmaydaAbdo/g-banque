package staport.finance.gBanque.factoring.service;

import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.factoring.dtos.request.FactoringRequestDto;
import staport.finance.gBanque.factoring.dtos.request.FactoringSearchDto;
import staport.finance.gBanque.factoring.dtos.response.FactoringResponseDto;

/**
 * Contrat de service pour le module Factoring.
 *
 * <p>Le contrôleur, et tout autre module consommateur, injectent uniquement cette interface
 * (DIP) — {@code FactoringServiceImpl} n'est jamais référencée depuis l'extérieur du module
 * (architecture.md, "Encapsulation des domaines").
 */
public interface IFactoringService {

    FactoringResponseDto createFactoring(FactoringRequestDto requestDTO) throws Exception;

    FactoringResponseDto updateFactoring(Long id, FactoringRequestDto requestDTO) throws Exception;

    void deleteFactoring(Long id);

    FactoringResponseDto findById(Long id);

    Page<FactoringResponseDto> findAll(FactoringSearchDto searchDTO, Pageable pageable);

    /** Exporte tous les factorings filtrés (sans pagination) avec les colonnes demandées ({@code null} : toutes). */
    byte[] exporter(FactoringSearchDto searchDTO, FormatExport format, List<String> colonnes);

    byte[] exportGlobalPdf();

    /** Opérations d'un marché, prêtes pour l'impression d'un état par marché (dossier PDF du marché). */
    List<EtatParMarchePdfService.Ligne> lignesEtatMarche(Long marcheId);
}
