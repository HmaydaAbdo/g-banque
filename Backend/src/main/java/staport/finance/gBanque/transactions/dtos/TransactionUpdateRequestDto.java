package staport.finance.gBanque.transactions.dtos;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Requête de modification d'une transaction déjà validée — mêmes champs, et la même politique
 * TVA (taux OU montant, résolu serveur via {@code TvaResolver}), que le dialogue de validation
 * générique (architecture.md, Règle 2). La transaction est la source de vérité d'une opération payée : elle porte aussi le
 * montant et la date d'émission, modifiables tant que le rapprochement n'est pas clôturé définitivement. La banque de
 * prélèvement, le rapprochement et la source ne sont pas éditables. La propagation vers l'entité source (dates,
 * libellé, observation, montant) est automatique — voir {@code TransactionSyncHandler}.
 */
public record TransactionUpdateRequestDto (

    @NotNull(message = "La date de valeur est obligatoire")
    LocalDate dateValeur,

    @NotNull(message = "La date d'opération est obligatoire")
    LocalDate dateOperation,

    @NotBlank(message = "Le libellé est obligatoire")
    String libelle,

    @NotBlank(message = "L'observation est obligatoire")
    String observation,

    Double tauxTva,

    BigDecimal montantTva,

    /**
     * Taux de TVA (%) du calcul théorique d'un agios d'escompte LCN : exigé uniquement lorsque la TVA
     * de sa transaction est modifiée en montant ; ignoré pour toute autre source.
     */
    BigDecimal tauxTvaCalcul,

    /**
     * Nouveau montant de la transaction ({@code null} = inchangé). Modifiable seulement tant que le rapprochement n'est pas
     * clôturé définitivement ; la TVA est alors à renseigner pour ce nouveau montant (taux ou montant).
     */
    @Positive(message = "Le montant doit être supérieur à zéro")
    BigDecimal montant,

    /**
     * Nouvelle date d'émission ({@code null} = inchangée). Mêmes conditions que le montant ; non modifiable pour les sources
     * dont la date d'émission est la date d'échéance contractuelle (CMT, Leasing).
     */
    LocalDate dateEmission,

    /** {@code true} si l'utilisateur confirme un dépassement du cumul des remboursements sur les déblocages (GBAN-40). */
    Boolean confirmerDepassement

) {
    /**
     * Exactement l'un des deux — {@code tauxTva} ou {@code montantTva} — doit être renseigné,
     * jamais les deux ni aucun. Même contrat que {@code TvaResolver}/les DTO de validation.
     */
    @JsonIgnore
    @AssertTrue(message = "Renseigner soit un taux de TVA, soit un montant de TVA, mais pas les deux")
    public boolean isSaisieTvaCoherente() {
        return (tauxTva == null) ^ (montantTva == null);
    }
}
