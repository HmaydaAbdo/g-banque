package staport.finance.gBanque.moyensDePaiements.recap.dtos.request;

import org.springframework.format.annotation.DateTimeFormat;
import staport.finance.gBanque.moyensDePaiements.synchronisation.enums.StatutMoyenPaiement;
import staport.finance.gBanque.transactions.enums.TransactionSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Critères de recherche pour les endpoints Recap Encaissement / Recap Décaissement des moyens de
 * paiement. Tous les champs sont optionnels. Les plages de dates portent sur la date d'émission
 * (ajoutée le 05/12/2026), la date d'opération et la date de valeur. La
 * recherche par montant est un champ unique (correspondance exacte), pas un intervalle — choix
 * validé avec HMAYDA le 13/08/2026.
 */
public record RecapMoyenPaiementSearchDto(

        Long banqueId,

        List<TransactionSource> sources,

        List<StatutMoyenPaiement> statuts,

        String libelle,

        String numero,

        BigDecimal montant,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate dateEmissionFrom,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate dateEmissionTo,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate dateOperationFrom,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate dateOperationTo,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate dateValeurFrom,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate dateValeurTo

) {
}
