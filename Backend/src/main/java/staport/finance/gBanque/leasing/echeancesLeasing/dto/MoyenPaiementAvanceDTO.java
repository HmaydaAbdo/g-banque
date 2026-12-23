package staport.finance.gBanque.leasing.echeancesLeasing.dto;

import staport.finance.gBanque.moyensDePaiements.lecture.TypeMoyenPaiement;
import staport.finance.gBanque.moyensDePaiements.synchronisation.enums.StatutMoyenPaiement;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Chèque, LCN, virement ou prélèvement qui règle (ou peut régler) l'avance ; sans numéro ni bénéficiaire pour un prélèvement. */
public record MoyenPaiementAvanceDTO(
        TypeMoyenPaiement type,
        Long id,
        String numero,
        String libelle,
        BigDecimal montant,
        StatutMoyenPaiement statut,
        LocalDate dateEmission,
        LocalDate dateOperation,
        LocalDate dateValeur,
        String beneficiaire,
        String nomBanque
) {}
