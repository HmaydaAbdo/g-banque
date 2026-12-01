package staport.finance.gBanque.moyensDePaiements.recap.services.interfaces;

import staport.finance.gBanque.reports.export.FormatExport;

import java.util.List;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.moyensDePaiements.recap.dtos.request.RecapMoyenPaiementSearchDto;
import staport.finance.gBanque.moyensDePaiements.recap.dtos.response.AgregatedRecapMoyenPaiementDto;

/**
 * Façade publique du Recap Encaissement / Recap Décaissement des moyens de paiement — vue
 * consolidée, tous statuts confondus, des 5 moyens de paiement (Chèques, LCN, Virements
 * nationaux, Virements internationaux, Mises à disposition), toutes banques confondues avec
 * filtre banque.
 */
public interface IRecapMoyenPaiementService {

    AgregatedRecapMoyenPaiementDto getEncaissements(Pageable pageable, RecapMoyenPaiementSearchDto searchDto);

    AgregatedRecapMoyenPaiementDto getDecaissements(Pageable pageable, RecapMoyenPaiementSearchDto searchDto);

    /**
     * Exporte le recap encaissement (mêmes critères que {@link #getEncaissements}, sans pagination)
     * dans le format demandé, avec les colonnes demandées ({@code null} ou vide : toutes).
     */
    byte[] exportEncaissements(RecapMoyenPaiementSearchDto searchDto, FormatExport format, List<String> colonnes);

    /** Pendant de {@link #exportEncaissements} pour le recap décaissement. */
    byte[] exportDecaissements(RecapMoyenPaiementSearchDto searchDto, FormatExport format, List<String> colonnes);
}
