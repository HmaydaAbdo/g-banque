package staport.finance.gBanque.cautions.services;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

import staport.finance.gBanque.cautions.dtos.request.CautionCreateDto;
import staport.finance.gBanque.cautions.dtos.response.CautionResponseDto;
import staport.finance.gBanque.cautions.dtos.request.CautionSearchCriteria;
import staport.finance.gBanque.cautions.dtos.request.CautionUpdateDto;
import staport.finance.gBanque.cautions.dtos.request.CloturerCautionRequest;
import staport.finance.gBanque.cautions.dtos.response.CloturerCautionResponse;
import staport.finance.gBanque.cautions.dtos.request.RouvrirCautionRequest;
import staport.finance.gBanque.cautions.dtos.response.RouvrirCautionResponse;
import staport.finance.gBanque.cautions.entities.Caution;

/**
 * Contrat de service pour le module Caution.
 *
 * <p>Le contrôleur injecte uniquement cette interface (DIP — Dependency Inversion Principle).
 * La classe concrète {@link CautionServiceImpl} n'est jamais référencée depuis l'extérieur.
 */
public interface ICautionService {

    /**
     * Crée une nouvelle caution.
     * Vérifie l'unicité du {@code numeroCaution} avant persistance.
     *
     * @param dto données de création
     * @return DTO de réponse avec toutes les associations résolues
     */
    CautionResponseDto creer(CautionCreateDto dto);

    /**
     * Modifie une caution existante.
     * Tous les champs sont modifiables, y compris {@code numeroCaution},
     * {@code dateDePrise} et {@code banqueId} — que la caution soit active ou déjà clôturée.
     *
     * <p>Règle métier : pour une caution déjà clôturée ({@code actif = false}),
     * {@code dateDeMainLevee} reste obligatoire, et toute correction d'un champ impactant le
     * calcul de la commission de clôture la recalcule automatiquement — bloqué si cette
     * commission est déjà réglée (PAYE) ou introuvable (caution clôturée avant l'introduction
     * de cette fonctionnalité).
     *
     * @param id  identifiant de la caution
     * @param dto données de modification
     * @return DTO de réponse mis à jour
     */
    CautionResponseDto modifier(Long id, CautionUpdateDto dto);

    /**
     * Récupère une caution par son identifiant avec toutes ses associations.
     *
     * @param id identifiant de la caution
     * @return DTO de réponse complet
     */
    CautionResponseDto getById(Long id);

    /**
     * Recherche paginée avec filtres dynamiques.
     *
     * @param criteres critères de filtrage (tous optionnels)
     * @param pageable pagination et tri
     * @return page de DTOs correspondant aux critères
     */
    Page<CautionResponseDto> rechercher(CautionSearchCriteria criteres, Pageable pageable);

    /**
     * Cautions rattachées à un appel d'offres donné (lien exact par numéro d'appel d'offres).
     * Utilisé par le contrôle des doublons de l'import en lot des demandes de caution.
     *
     * @param numeroAppelOffres numéro d'appel d'offres (comparé sans casse ni espaces de bordure)
     */
    List<CautionResponseDto> rechercherParNumeroAppelOffres(String numeroAppelOffres);

    /**
     * Suppression physique (hard delete) de la caution.
     *
     * <p>Règle métier : la suppression est interdite lorsque la caution est inactive
     * ({@code actif = false}). Lève une
     * {@link staport.finance.gBanque.cautions.exceptions.CautionBusinessException} dans ce cas.
     *
     * @param id identifiant de la caution
     */
    void supprimer(Long id);

    /**
     * Clôture une caution active : génère la commission de clôture selon la stratégie
     * de la banque (avec prorata temporis pour AWB, mois complet pour les autres),
     * génère la TVA si la stratégie l'exige, puis marque la caution inactive avec
     * sa date de main levée.
     *
     * <p>Contraintes :
     * <ul>
     *   <li>La caution doit être active ({@code actif = true})</li>
     *   <li>{@code dateDeMainLevee} ≥ {@code dateDePrise}</li>
     *   <li>Une stratégie doit exister pour la banque de la caution</li>
     * </ul>
     *
     * @param id      identifiant de la caution
     * @param request contient la date de main levée obligatoire
     * @return caution clôturée + commission générée
     */
    CloturerCautionResponse cloturer(Long id, CloturerCautionRequest request);

    /**
     * Rouvre une caution clôturée par erreur (annulation de la main levée).
     *
     * <p>La caution redevient active et sa date de main levée est effacée. La commission de
     * clôture (et sa TVA) est supprimée si elle n'est pas encore réglée ; si elle est déjà
     * réglée ({@code PAYE}), elle est conservée et la réponse porte un avertissement.
     *
     * @param id      identifiant de la caution (doit être clôturée)
     * @param request motif obligatoire
     */
    RouvrirCautionResponse rouvrir(Long id, RouvrirCautionRequest request);

    /**
     * Méthode interne — récupère l'entité brute ou lève une exception.
     * Exposée dans l'interface pour permettre son usage inter-services si nécessaire.
     *
     * @param id identifiant de la caution
     * @return entité {@link Caution}
     */
    Caution trouverOuLeverException(Long id);

    /**
     * Génère un export PDF de l'intégralité des cautions correspondant aux critères fournis.
     *
     * <p>Contrairement à {@link #rechercher}, cette méthode ignore toute pagination — elle
     * imprime la totalité des résultats filtrés, pas seulement la page actuellement affichée
     * à l'écran.
     *
     * @param criteres critères de filtrage (tous optionnels — mêmes filtres que la recherche paginée)
     * @param colonnes clés des colonnes à inclure dans le PDF, dans l'ordre canonique du module
     *                 (voir {@code CautionServiceImpl.CAUTION_EXPORT_COLUMNS}) ; {@code null} ou
     *                 vide = toutes les colonnes (comportement par défaut, rétrocompatible)
     * @return contenu binaire du PDF généré
     */
    byte[] exporterPdf(CautionSearchCriteria criteres, List<String> colonnes);

    /**
     * Génère un export Excel (.xlsx) de l'intégralité des cautions correspondant aux critères
     * fournis — mêmes règles que {@link #exporterPdf} (pas de pagination, mêmes colonnes
     * sélectionnables), seul le format de sortie diffère.
     *
     * @param criteres critères de filtrage (tous optionnels — mêmes filtres que la recherche paginée)
     * @param colonnes clés des colonnes à inclure, dans l'ordre canonique du module
     *                 (voir {@code CautionServiceImpl.CAUTION_EXPORT_COLUMNS}) ; {@code null} ou
     *                 vide = toutes les colonnes (comportement par défaut, rétrocompatible)
     * @return contenu binaire du classeur Excel généré
     */
    byte[] exporterExcel(CautionSearchCriteria criteres, List<String> colonnes);
}
