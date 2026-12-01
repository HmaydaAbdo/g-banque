package staport.finance.gBanque.prefinancement.services;

import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.prefinancement.dtos.request.PrefinancementRequestDTO;
import staport.finance.gBanque.prefinancement.dtos.request.PrefinancementSearchDTO;
import staport.finance.gBanque.prefinancement.dtos.response.PrefinancementResponseDTO;

/**
 * Contrat de service pour le module Préfinancement.
 *
 * <p>Le contrôleur, et tout autre module consommateur, injectent uniquement cette interface
 * (DIP) — {@code PrefinancementServiceImpl} n'est jamais référencée depuis l'extérieur du module
 * (architecture.md, "Encapsulation des domaines").
 */
public interface IPrefinancementService {

    PrefinancementResponseDTO createPrefinancement(PrefinancementRequestDTO requestDTO) throws Exception;

    PrefinancementResponseDTO updatePrefinancement(Long id, PrefinancementRequestDTO requestDTO) throws Exception;

    void deletePrefinancement(Long id);

    PrefinancementResponseDTO findById(Long id);

    Page<PrefinancementResponseDTO> findAll(PrefinancementSearchDTO searchDTO, Pageable pageable);

    /** Exporte tous les préfinancements filtrés (sans pagination) avec les colonnes demandées ({@code null} : toutes). */
    byte[] exporter(PrefinancementSearchDTO searchDTO, FormatExport format, List<String> colonnes);

    byte[] exportGlobalPdf();

    /** Opérations d'un marché, prêtes pour l'impression d'un état par marché (dossier PDF du marché). */
    List<EtatParMarchePdfService.Ligne> lignesEtatMarche(Long marcheId);
}
