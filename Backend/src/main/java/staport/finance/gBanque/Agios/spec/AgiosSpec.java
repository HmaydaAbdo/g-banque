package staport.finance.gBanque.Agios.spec;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import staport.finance.gBanque.Agios.dtos.AgiosSearchDto;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.prefinancement.enums.Status;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Specifications JPA pour le module Agios.
 * Convention : {@code AgiosSpec.searchByCriteria(AgiosSearchDto)}.
 */
public class AgiosSpec {

    private AgiosSpec() {}

    // ── Entrée principale ─────────────────────────────────────────────────────

    /**
     * Agios répondant aux critères (export de la liste) : les agios de marché fusionnés n'y figurent pas, leur groupe
     * les représente (GBAN-93) ; leur montant n'est ainsi pas compté deux fois.
     */
    public static Specification<Agios> searchByCriteria(AgiosSearchDto dto) {
        Specification<Agios> criteres = criteres(dto);
        return (root, query, cb) -> {
            Subquery<Long> membreRetenu = query.subquery(Long.class);
            Root<Agios> membre = membreRetenu.from(Agios.class);
            membreRetenu.select(membre.get("id")).where(
                    cb.equal(membre.get("agiosGroupeId"), root.get("id")),
                    predicat(criteres, membre, query, cb));
            return cb.and(
                    cb.isNull(root.get("agiosGroupeId")),
                    cb.or(predicat(criteres, root, query, cb), cb.and(cb.isTrue(root.get("groupe")), cb.exists(membreRetenu))));
        };
    }

    private static Specification<Agios> criteres(AgiosSearchDto dto) {
        return Specification
                .where(hasBanque(dto.banqueId()))
                .and(hasLibelle(dto.libelle()))
                .and(hasStatus(dto.status()))
                .and(byDateEmissionRange(dto.dateEmissionDebut(), dto.dateEmissionFin()))
                .and(byDateOperationRange(dto.dateOperationDebut(), dto.dateOperationFin()))
                .and(byDateValeurRange(dto.dateValeurDebut(), dto.dateValeurFin()))
                .and(hasMarche(dto.marcheId()))
                .and(hasType(dto.typeAgios()));
    }

    /** Agios d'un type ; sans filtre si aucun type n'est choisi. */
    public static Specification<Agios> hasType(TypeAgios type) {
        return (root, query, cb) -> type == null ? null : cb.equal(root.get("typeAgios"), type);
    }

    /** Agios d'un marché (GBAN-93) ; sans filtre si aucun marché n'est choisi. */
    public static Specification<Agios> hasMarche(Long marcheId) {
        return (root, query, cb) -> marcheId == null ? null : cb.equal(root.get("marche").get("id"), marcheId);
    }

    /**
     * Recherche de l'écran « Liste des agios » : uniquement les agios principaux hors membres d'un groupe, un principal
     * étant retenu quand il répond lui-même aux critères ou quand l'un de ses compléments, ou pour un groupe l'un de
     * ses agios de marché (GBAN-93), y répond (ils sont alors affichés sous lui).
     */
    public static Specification<Agios> principauxSelonCriteres(AgiosSearchDto dto) {
        Specification<Agios> criteres = criteres(dto);
        return (root, query, cb) -> {
            Subquery<Long> complementRetenu = query.subquery(Long.class);
            Root<Agios> complement = complementRetenu.from(Agios.class);
            complementRetenu.select(complement.get("id")).where(
                    cb.equal(complement.get("agiosPrincipalId"), root.get("id")),
                    predicat(criteres, complement, query, cb));
            Subquery<Long> membreRetenu = query.subquery(Long.class);
            Root<Agios> membre = membreRetenu.from(Agios.class);
            membreRetenu.select(membre.get("id")).where(
                    cb.equal(membre.get("agiosGroupeId"), root.get("id")),
                    predicat(criteres, membre, query, cb));
            return cb.and(
                    cb.isNull(root.get("agiosPrincipalId")),
                    cb.isNull(root.get("agiosGroupeId")),
                    cb.or(predicat(criteres, root, query, cb), cb.exists(complementRetenu), cb.exists(membreRetenu)));
        };
    }

    /** Prédicat des critères, ou « toujours vrai » quand aucun critère n'est renseigné. */
    private static Predicate predicat(Specification<Agios> spec, Root<Agios> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        Predicate p = spec.toPredicate(root, query, cb);
        return p != null ? p : cb.conjunction();
    }

    // ── Filtres unitaires ─────────────────────────────────────────────────────

    public static Specification<Agios> hasBanque(Long banqueId) {
        return (root, query, cb) -> {
            if (banqueId == null) return null;
            return cb.equal(root.get("banque").get("id"), banqueId);
        };
    }

    public static Specification<Agios> hasLibelle(String libelle) {
        return (root, query, cb) -> {
            if (libelle == null || libelle.isBlank()) return null;
            return cb.like(cb.lower(root.get("libelle")), "%" + libelle.toLowerCase() + "%");
        };
    }

    public static Specification<Agios> hasStatus(Enum<?> status) {
        return (root, query, cb) -> {
            if (status == null) return null;
            return cb.equal(root.get("status"), status);
        };
    }

    /** Montant affiché d'un agios : le facturé s'il existe, sinon le calculé. */
    public static Specification<Agios> hasMontant(BigDecimal montant) {
        return (root, query, cb) -> {
            if (montant == null) return null;
            return cb.equal(cb.coalesce(root.<BigDecimal>get("montantFacture"), root.<BigDecimal>get("montantCalcule")), montant);
        };
    }

    /** Filtre générique par plage de dates sur un champ {@link LocalDate} de l'entité. */
    private static Specification<Agios> byDateRange(String field, LocalDate debut, LocalDate fin) {
        return (root, query, cb) -> {
            if (debut != null && fin != null) return cb.between(root.get(field), debut, fin);
            if (debut != null) return cb.greaterThanOrEqualTo(root.get(field), debut);
            if (fin != null) return cb.lessThanOrEqualTo(root.get(field), fin);
            return null;
        };
    }

    public static Specification<Agios> byDateEmissionRange(LocalDate debut, LocalDate fin) {
        return byDateRange("dateEmission", debut, fin);
    }

    public static Specification<Agios> byDateOperationRange(LocalDate debut, LocalDate fin) {
        return byDateRange("dateOperation", debut, fin);
    }

    public static Specification<Agios> byDateValeurRange(LocalDate debut, LocalDate fin) {
        return byDateRange("dateValeur", debut, fin);
    }

    public static Specification<Agios> outstandingUntil(LocalDate until) {
        return (root, query, cb) -> cb.and(
                cb.equal(root.get("status"), Status.PREVU),
                cb.lessThanOrEqualTo(root.get("dateEmission"), until)
        );
    }

    public static Specification<Agios> outstandingBetween(LocalDate from, LocalDate until) {
        return (root, query, cb) -> cb.and(
                cb.equal(root.get("status"), Status.PREVU),
                cb.greaterThanOrEqualTo(root.get("dateEmission"), from),
                cb.lessThanOrEqualTo(root.get("dateEmission"), until)
        );
    }
}
