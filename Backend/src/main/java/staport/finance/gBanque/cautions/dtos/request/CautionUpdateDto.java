package staport.finance.gBanque.cautions.dtos.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO de modification d'une caution.
 *
 * <p>Tous les champs sont modifiables — y compris {@code numeroCaution},
 * {@code dateDePrise} et {@code banqueId} — que la caution soit active ou déjà clôturée.
 *
 * <p>Règle métier : pour une caution déjà clôturée ({@code actif = false}),
 * {@code dateDeMainLevee} reste obligatoire (une caution clôturée ne peut pas redevenir
 * "sans main levée" via cette modification), et toute correction d'un champ impactant le
 * calcul de la commission de clôture (banque, montant, taux, dates) la recalcule
 * automatiquement — bloqué si cette commission est déjà réglée (PAYE) ou introuvable. Cette
 * logique est appliquée au niveau service, pas au niveau DTO.
 */
public record CautionUpdateDto(

    @NotNull(message = "L'identifiant de la banque est obligatoire")
    Long banqueId,

    @NotNull(message = "L'identifiant de la nature est obligatoire")
    Long natureId,

    /* Obligatoire sauf pour une caution provisoire (contrôlé au niveau service). */
    Long marcheId,

    @NotNull(message = "La date de prise est obligatoire")
    @PastOrPresent(message = "La date de prise ne peut pas être dans le futur")
    LocalDate dateDePrise,

    /* Optionnel — null si la caution est encore active. */
    LocalDate dateDeMainLevee,

    @NotBlank(message = "Le numéro de caution est obligatoire")
    @Size(max = 100, message = "Le numéro de caution ne peut pas dépasser 100 caractères")
    String numeroCaution,

    @NotBlank(message = "La désignation est obligatoire")
    String designation,

    @NotBlank(message = "L'organisme est obligatoire")
    String organisme,

    @NotNull(message = "Le montant est obligatoire")
    @DecimalMin(value = "0.01", message = "Le montant doit être strictement positif")
    @Digits(integer = 17, fraction = 2, message = "Format montant invalide (max 17 entiers, 2 décimales)")
    BigDecimal montant,

    @NotNull(message = "Le taux est obligatoire")
    @DecimalMin(value = "0.000000", inclusive = true, message = "Le taux ne peut pas être négatif")
    @DecimalMax(value = "100.000000", message = "Le taux ne peut pas dépasser 100%")
    @Digits(integer = 3, fraction = 6, message = "Format taux invalide (max 3 entiers, 6 décimales)")
    BigDecimal taux,

    /* Facultatif, caution provisoire uniquement (contrôlé au niveau service) : lien avec l'appel d'offres. */
    @Size(max = 100, message = "Le numéro d'appel d'offres ne peut pas dépasser 100 caractères")
    String numeroAppelOffres

) {}
