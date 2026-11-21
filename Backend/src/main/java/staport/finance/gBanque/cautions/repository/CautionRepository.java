package staport.finance.gBanque.cautions.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import staport.finance.gBanque.cautions.entities.Caution;

import java.util.List;
import java.util.Optional;

/**
 * Repository JPA pour l'entité {@link Caution}.
 *
 * <p>Stratégie anti-N+1 :
 * <ul>
 *   <li>{@code findByIdAvecAssociations} utilise le {@code @EntityGraph "Caution.avecAssociations"}
 *       pour charger banque, nature et marche en une seule requête JOIN (usage : getById).</li>
 *   <li>{@code findAll(Specification, Pageable)} avec {@code @EntityGraph} pour la recherche paginée
 *       — évite N requêtes supplémentaires pour chaque association lors du parcours de page.</li>
 * </ul>
 */
public interface CautionRepository extends JpaRepository<Caution, Long>,
                                           JpaSpecificationExecutor<Caution> {

    /**
     * Recherche par ID avec chargement des associations en une seule requête.
     * Utiliser exclusivement pour {@code getById} — pas pour les listes.
     */
    @EntityGraph(value = "Caution.avecAssociations")
    @Query("SELECT c FROM Caution c WHERE c.id = :id")
    Optional<Caution> findByIdAvecAssociations(@Param("id") Long id);

    /**
     * Recherche paginée avec critères dynamiques et chargement des associations.
     * L'EntityGraph garantit zéro requête N+1 lors du mapping vers le DTO.
     */
    @EntityGraph(value = "Caution.avecAssociations")
    Page<Caution> findAll(Specification<Caution> spec, Pageable pageable);

    /**
     * Recherche non paginée avec critères dynamiques — utilisée exclusivement par l'export PDF
     * afin d'imprimer l'intégralité des cautions correspondant aux filtres (pas seulement la
     * page affichée à l'écran). L'EntityGraph garantit zéro requête N+1 lors du mapping.
     */
    @EntityGraph(value = "Caution.avecAssociations")
    List<Caution> findAll(Specification<Caution> spec, Sort sort);

    /**
     * Charge toutes les cautions actives avec leurs associations (banque + nature + marche)
     * en une seule requête JOIN — utilisé exclusivement par la génération de commissions.
     *
     * <p>L'EntityGraph garantit zéro requête N+1 lors du parcours des cautions
     * dans le service de génération.
     */
    @EntityGraph(value = "Caution.avecAssociations")
    @Query("SELECT c FROM Caution c WHERE c.actif = true")
    List<Caution> findActivesAvecBanqueEtNature();

    /**
     * Cautions d'une banque qui mobilisent le plafond à la date donnée : prise à cette date ou avant, et main
     * levée absente ou postérieure à cette date (une main levée le jour {@code date} libère le plafond ce jour-là).
     * Utilisé exclusivement par le calcul d'encours des lignes fonctionnelles de caution.
     */
    @EntityGraph(value = "Caution.avecAssociations")
    @Query("SELECT c FROM Caution c WHERE c.banque.id = :banqueId AND c.dateDePrise <= :date "
            + "AND (c.dateDeMainLevee IS NULL OR c.dateDeMainLevee > :date)")
    List<Caution> findMobilisantesALaDate(@Param("banqueId") Long banqueId, @Param("date") java.time.LocalDate date);

    /**
     * Vérifie l'unicité du numéro de caution — utilisé avant création et modification.
     */
    boolean existsByNumeroCaution(String numeroCaution);

    /**
     * Cautions rattachées à un appel d'offres (comparaison sans casse ni espaces de bordure) — utilisé
     * par le contrôle des doublons de l'import en lot des demandes.
     */
    @EntityGraph(value = "Caution.avecAssociations")
    @Query("SELECT c FROM Caution c WHERE lower(trim(c.numeroAppelOffres)) = lower(trim(:numero)) ORDER BY c.id")
    List<Caution> findByNumeroAppelOffres(@Param("numero") String numeroAppelOffres);

    /**
     * Vérifie l'unicité en excluant la caution courante — utilisé lors de la modification.
     */
    boolean existsByNumeroCautionAndIdNot(String numeroCaution, Long id);

    /**
     * Compte les cautions par statut — utilisé par {@code CautionMetrics}
     * ({@code gbanque.caution.active.count} / {@code gbanque.caution.expired.count}).
     */
    long countByActif(boolean actif);
}
