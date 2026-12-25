package staport.finance.gBanque.leasing.echeancesLeasing.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import staport.finance.gBanque.leasing.contratLeasing.entities.ContratLeasing;
import staport.finance.gBanque.leasing.echeancesLeasing.entities.EcheanceLeasing;
import staport.finance.gBanque.leasing.echeancesLeasing.enums.StatutEcheanceLeasing;
import staport.finance.gBanque.moyensDePaiements.lecture.TypeMoyenPaiement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository pour l'entité EcheanceLeasing.
 * Fournit des opérations CRUD, de recherche et la capacité d'exécuter des Specifications.
 */
@Repository
public interface EcheanceLeasingRepository extends JpaRepository<EcheanceLeasing, Long>, JpaSpecificationExecutor<EcheanceLeasing> {

    /**
     * Trouve toutes les échéances associées à un contrat de leasing donné.
     * @param contratLeasing Le contrat de leasing dont on veut récupérer les échéances.
     * @return Une liste d'échéances pour le contrat spécifié.
     */
    List<EcheanceLeasing> findByContratLeasing(ContratLeasing contratLeasing);


    Optional<EcheanceLeasing> findByIdAndContratLeasingId(Long id, Long contratLeasingId);

    /**
     * Supprime toutes les échéances associées à un contrat de leasing donné.
     * @param contratLeasing Le contrat de leasing dont les échéances doivent être supprimées.
     */
    void deleteByContratLeasing(ContratLeasing contratLeasing);

    // méthode pour vérifier l'existence d'au moins une échéance payée.
    boolean existsByContratLeasingIdAndStatutPaiement(Long contratLeasingId, StatutEcheanceLeasing statutPaiement);

    List<EcheanceLeasing> findByStatutPaiement(StatutEcheanceLeasing statut);

    long countByStatutPaiement(StatutEcheanceLeasing statut);

    List<EcheanceLeasing> findByContratLeasingId(Long contratId);

    /** Échéance n°{@code numeroEcheance} d'un contrat (l'avance est toujours la n°1). */
    Optional<EcheanceLeasing> findByContratLeasingIdAndNumeroEcheance(Long contratId, Integer numeroEcheance);

    /** Ce chèque / cette LCN / ce virement / ce prélèvement règle-t-il déjà l'avance d'un contrat ? */
    boolean existsByMoyenPaiementTypeAndMoyenPaiementId(TypeMoyenPaiement type, Long moyenPaiementId);

    /**
     * Identifiants des moyens de paiement du type donné déjà rattachés à une avance, hors celle du contrat
     * {@code exceptContratId} (qui peut conserver son propre moyen de paiement).
     */
    @Query("SELECT e.moyenPaiementId FROM EcheanceLeasing e WHERE e.moyenPaiementType = :type "
            + "AND (:exceptContratId IS NULL OR e.contratLeasing.id <> :exceptContratId)")
    List<Long> findMoyenPaiementIdsRattaches(@Param("type") TypeMoyenPaiement type,
                                             @Param("exceptContratId") Long exceptContratId);

    /**
     * Nombre d'échéances PREVU dont la date tombe entre aujourd'hui et aujourd'hui+nbJours (inclus).
     * Utilisé par les métriques Gauge J-7 / J-30.
     */
    @Query("SELECT COUNT(e) FROM EcheanceLeasing e " +
           "WHERE e.statutPaiement = :statut " +
           "AND e.dateEcheance >= :debut " +
           "AND e.dateEcheance <= :fin")
    long countByStatutPaiementAndDateEcheanceBetween(
            @Param("statut") StatutEcheanceLeasing statut,
            @Param("debut") LocalDate debut,
            @Param("fin") LocalDate fin);

    /**
     * Total TTC de toutes les échéances d'un contrat (loyer + valeur résiduelle),
     * tous statuts confondus. Utilisé par le tableau d'amortissement.
     * Filtre sur l'ID du contrat uniquement (pas l'entité) — évite à EcheanceLeasingService
     * de dépendre du Repository du module contratLeasing.
     */
    @Query("SELECT COALESCE(SUM(e.montantTTC), 0) FROM EcheanceLeasing e WHERE e.contratLeasing.id = :contratId")
    BigDecimal sumMontantTTCByContratLeasingId(@Param("contratId") Long contratId);

    /**
     * Total TTC déjà payé (statut PAYE) des échéances d'un contrat.
     * Utilisé par le tableau d'amortissement.
     */
    @Query("SELECT COALESCE(SUM(e.montantTTC), 0) FROM EcheanceLeasing e " +
           "WHERE e.contratLeasing.id = :contratId AND e.statutPaiement = :statut")
    BigDecimal sumMontantTTCByContratLeasingIdAndStatutPaiement(
            @Param("contratId") Long contratId,
            @Param("statut") StatutEcheanceLeasing statut);

    /**
     * Total TTC des échéances, groupé par contrat — une ligne {@code [contratId, total]} par contrat
     * ayant au moins une échéance. Évite une requête par contrat lors des exports.
     */
    @Query("SELECT e.contratLeasing.id, SUM(e.montantTTC) FROM EcheanceLeasing e " +
           "WHERE e.contratLeasing.id IN :contratIds GROUP BY e.contratLeasing.id")
    List<Object[]> sumMontantTTCGroupedByContrat(@Param("contratIds") Collection<Long> contratIds);

    /**
     * Total TTC des échéances au statut donné, groupé par contrat — une ligne {@code [contratId, total]}
     * par contrat ayant au moins une échéance à ce statut.
     */
    @Query("SELECT e.contratLeasing.id, SUM(e.montantTTC) FROM EcheanceLeasing e " +
           "WHERE e.contratLeasing.id IN :contratIds AND e.statutPaiement = :statut GROUP BY e.contratLeasing.id")
    List<Object[]> sumMontantTTCGroupedByContratAndStatut(
            @Param("contratIds") Collection<Long> contratIds,
            @Param("statut") StatutEcheanceLeasing statut);

    /**
     * Prélèvement par mois : total TTC des échéances, payées ou non, dont la date tombe dans la période — une ligne
     * {@code [année, mois, total]} par mois ayant au moins une échéance.
     */
    @Query("SELECT YEAR(e.dateEcheance), MONTH(e.dateEcheance), SUM(e.montantTTC) FROM EcheanceLeasing e " +
           "WHERE e.dateEcheance BETWEEN :debut AND :fin GROUP BY YEAR(e.dateEcheance), MONTH(e.dateEcheance)")
    List<Object[]> sumMontantTTCParMoisEcheance(@Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    /**
     * Investissement par mois : total TTC de toutes les échéances (avance et valeur résiduelle comprises) des contrats
     * dont la date de début tombe dans la période — une ligne {@code [année, mois, total]} par mois de début.
     */
    @Query("SELECT YEAR(c.dateDebut), MONTH(c.dateDebut), SUM(e.montantTTC) FROM EcheanceLeasing e JOIN e.contratLeasing c " +
           "WHERE c.dateDebut BETWEEN :debut AND :fin GROUP BY YEAR(c.dateDebut), MONTH(c.dateDebut)")
    List<Object[]> sumMontantTTCParMoisDebutContrat(@Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    /** Total TTC de toutes les échéances des contrats commencés au plus tard à la date donnée. */
    @Query("SELECT COALESCE(SUM(e.montantTTC), 0) FROM EcheanceLeasing e WHERE e.contratLeasing.dateDebut <= :date")
    BigDecimal sumMontantTTCContratsCommencesAu(@Param("date") LocalDate date);

    /** Total TTC des échéances au statut donné, échues au plus tard à la date donnée, des contrats commencés à cette date. */
    @Query("SELECT COALESCE(SUM(e.montantTTC), 0) FROM EcheanceLeasing e " +
           "WHERE e.contratLeasing.dateDebut <= :date AND e.dateEcheance <= :date AND e.statutPaiement = :statut")
    BigDecimal sumMontantTTCEchuContratsCommencesAu(@Param("date") LocalDate date,
                                                    @Param("statut") StatutEcheanceLeasing statut);
}
