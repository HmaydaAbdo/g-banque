package staport.finance.gBanque.LigneFonctionnelle.generalLignes.services;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.entities.NatureLigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneFonctionnelleChartData;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneFonctionnelleRequest;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneFonctionnelleResponse;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneFonctionnelleSearchCriteria;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.SousLigneRequestDto;
import staport.finance.gBanque.droitConstate.dtos.response.AgregatedSuivieDcLigneResponseDto;
import staport.finance.gBanque.moyensDePaiements.lcn.dtos.AgregatedSuivieLcnLigneResponseDto;
import staport.finance.gBanque.factoring.dtos.response.AgregatedSuivieFactoringLigneResponseDto;
import staport.finance.gBanque.prefinancement.dtos.response.AgregatedSuiviePrefiLigneResponseDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Service contract for the LigneFonctionnelle (générale) module.
 *
 * Controllers must inject this interface (DIP), never the concrete class.
 * The concrete implementation is {@code LigneFonctionnelleService}.
 */
public interface ILigneFonctionnelleService {

    /**
     * @param banque             résolue par le Controller ({@code IBanqueService.findOrThrow}) —
     *                           évite d'injecter {@code BanqueRepository} ici et le cycle de beans
     *                           avec {@code IBanqueService} (qui injecte déjà {@code ILigneFonctionnelleService}).
     * @param nature             résolue par le Controller ({@code INatureLigneFonctionnelleService.findOrThrow}),
     *                           même raison.
     * @param sousLigneNatures   natures des sous-lignes de {@code request.sousLignes()}, résolues par
     *                           le Controller et indexées par {@code natureLigneFonctionnelleId} ; vide
     *                           si la requête ne contient pas de sous-lignes.
     */
    LigneFonctionnelleResponse createLigneFonctionnelle(
            LigneFonctionnelleRequest request, Banque banque, NatureLigneFonctionnelle nature,
            Map<Long, NatureLigneFonctionnelle> sousLigneNatures);

    LigneFonctionnelleResponse getLigneFonctionnelleById(Long id);

    /**
     * Détail d'une ligne de caution à une date : plafond, encours, disponible et cautions qui composent l'encours.
     *
     * @param dateReference date de consultation ; {@code null} = aujourd'hui, une date future est refusée
     * @throws staport.finance.gBanque.exception.customExceptions.ValidationException si la ligne n'est pas une ligne de caution
     */
    staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneCautionsResponse getCautionsDeLaLigne(Long id, java.time.LocalDate dateReference);

    /**
     * @param dateReference date D à laquelle l'encours et le disponible sont calculés (lignes de caution,
     *                      Préfinancement, Droit Constaté, Factoring) ; {@code null} = aujourd'hui. Une date
     *                      postérieure à aujourd'hui est refusée.
     * @param payeSeulement vrai pour ne compter que les mouvements payés (Préfinancement, Droit Constaté, Factoring) ;
     *                      faux pour la vue prévisionnelle (payés + prévus)
     */
    Page<LigneFonctionnelleResponse> getPaginatedLigneFonctionnelles(
            LigneFonctionnelleSearchCriteria criteria, Pageable pageable, java.time.LocalDate dateReference,
            boolean payeSeulement);

    Page<LigneFonctionnelleResponse> getPaginatedLignesFonctionnellesByBanqueId(
            Long banqueId, LigneFonctionnelleSearchCriteria criteria, Pageable pageable);

    Page<LigneFonctionnelleResponse> getPaginatedLignesFonctionnellesByMarcheId(
            Long marcheId, LigneFonctionnelleSearchCriteria criteria, Pageable pageable);

    /**
     * @param banque  résolue par le Controller — voir {@link #createLigneFonctionnelle}.
     * @param nature  résolue par le Controller — voir {@link #createLigneFonctionnelle}.
     * @param sousLigneNatures natures des sous-lignes reçues pour remplacement, résolues par le Controller.
     */
    LigneFonctionnelleResponse updateLigneFonctionnelle(
            Long id, LigneFonctionnelleRequest request, Banque banque, NatureLigneFonctionnelle nature,
            Map<Long, NatureLigneFonctionnelle> sousLigneNatures);

    /**
     * @param sousLigneNatures natures des sous-lignes résolues par le Controller, indexées par
     *                         {@code natureLigneFonctionnelleId} — voir {@link #createLigneFonctionnelle}.
     */
    LigneFonctionnelleResponse manageSousLignes(
            Long ligneMereId, List<SousLigneRequestDto> sousLignesRequests,
            Map<Long, NatureLigneFonctionnelle> sousLigneNatures);

    void deactivateLigneFonctionnelle(Long ligneId);

    void deleteLigneFonctionnelle(Long id);

    LigneFonctionnelleChartData getHistoricalChartData(Long banqueId, Long natureLigneFonctionnelleId);

    AgregatedSuiviePrefiLigneResponseDto getSuiviePrefiLigneResponse(Long lineId, Pageable pageable);

    AgregatedSuivieDcLigneResponseDto getSuivieDcLigneResponse(Long lineId, Pageable pageable);

    AgregatedSuivieFactoringLigneResponseDto getSuivieFactoringLigneResponse(Long lineId, Pageable pageable);

    AgregatedSuivieLcnLigneResponseDto getSuivieLcnLigneResponse(Long lineId, Pageable pageable);

    BigDecimal getPlafondFCInternal(Long banqueId, Long fcNatureId);

    /**
     * Lignes fonctionnelles générales actives (une par couple banque + nature), encours et solde
     * inclus, pour les natures données. Une ligne sans marché est préférée à une ligne rattachée
     * à des marchés lorsqu'un même couple en compte plusieurs.
     */
    List<LigneFonctionnelleResponse> getLignesActivesParNatures(java.util.Collection<Long> natureIds);

    Map<Long, BigDecimal> getActivePlafondsForBanks(List<Long> bankIds, String fcCode);

    /**
     * Indique si une banque possède au moins une ligne fonctionnelle active.
     * Utilisé comme guard de suppression dans {@code IBanqueService#deleteBanque}.
     */
    boolean hasActiveLignesForBanque(Long banqueId);

    /**
     * Indique si au moins une ligne fonctionnelle générale référence cette nature.
     * Utilisé comme guard de suppression dans {@code NatureLigneFonctionnelleService}.
     */
    boolean existsByNatureId(Long natureId);

    /**
     * Exporte en PDF l'intégralité des lignes fonctionnelles générales (mères/indépendantes)
     * correspondant aux filtres fournis (mêmes critères que {@link #getPaginatedLigneFonctionnelles})
     * — sans pagination. Réutilisé par les écrans encours ({@code criteria.actif() == true}) et
     * archivées ({@code criteria.actif() == false}).
     */
    /** Export PDF ou Excel de la liste filtrée à la date de consultation, avec les colonnes demandées ({@code null} : toutes). */
    byte[] exporter(LigneFonctionnelleSearchCriteria criteria, java.time.LocalDate dateReference, boolean payeSeulement,
                    staport.finance.gBanque.reports.export.FormatExport format, java.util.List<String> colonnes);
}
