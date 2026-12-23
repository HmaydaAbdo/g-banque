package staport.finance.gBanque.prelevements.service;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.moyensDePaiements.lecture.MoyenPaiementReader;
import staport.finance.gBanque.moyensDePaiements.lecture.MoyenPaiementResume;
import staport.finance.gBanque.moyensDePaiements.lecture.RechercheMoyenPaiement;
import staport.finance.gBanque.moyensDePaiements.lecture.TypeMoyenPaiement;
import staport.finance.gBanque.moyensDePaiements.synchronisation.enums.StatutMoyenPaiement;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prelevements.entitie.Prelevement;
import staport.finance.gBanque.prelevements.repository.PrelevementRepository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Lecture des prélèvements par un autre domaine (règlement de l'avance d'un contrat de leasing).
 * <p>
 * Un prélèvement est toujours un décaissement, ne s'annule pas (PRÉVU ou PAYÉ) et ne porte ni numéro ni bénéficiaire :
 * son libellé le désigne et sert à le rechercher.
 */
@Component
public class PrelevementAvanceReader implements MoyenPaiementReader {

    /** Colonne {@code prelevement.libelle} : varchar(150). */
    private static final int LONGUEUR_MAX_LIBELLE = 150;

    private final PrelevementRepository prelevementRepository;

    public PrelevementAvanceReader(PrelevementRepository prelevementRepository) {
        this.prelevementRepository = prelevementRepository;
    }

    @Override
    public TypeMoyenPaiement type() {
        return TypeMoyenPaiement.PRELEVEMENT;
    }

    @Override
    public int longueurMaxLibelle() {
        return LONGUEUR_MAX_LIBELLE;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MoyenPaiementResume> findById(Long id) {
        return prelevementRepository.findById(id).map(PrelevementAvanceReader::toResume);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MoyenPaiementResume> findDecaissementsNonAnnules(String recherche, Collection<Long> idsExclus, Pageable pageable) {
        Specification<Prelevement> spec = (root, query, cb) -> {
            List<Predicate> predicats = new ArrayList<>();
            if (!idsExclus.isEmpty()) {
                predicats.add(cb.not(root.get("id").in(idsExclus)));
            }
            Predicate recherchee = RechercheMoyenPaiement.parNumeroOuMontant(cb, root.get("libelle"), root.get("montant"), recherche);
            if (recherchee != null) {
                predicats.add(recherchee);
            }
            return cb.and(predicats.toArray(new Predicate[0]));
        };
        Pageable parId = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
        return prelevementRepository.findAll(spec, parId).map(PrelevementAvanceReader::toResume);
    }

    @Override
    @Transactional
    public void modifierTextes(Long id, UnaryOperator<String> libelle, UnaryOperator<String> observation) {
        Prelevement prelevement = prelevementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prélèvement introuvable avec l'ID: " + id));
        prelevement.setLibelle(libelle.apply(prelevement.getLibelle()));
        prelevement.setObservation(observation.apply(prelevement.getObservation()));
        prelevementRepository.save(prelevement);
    }

    private static MoyenPaiementResume toResume(Prelevement p) {
        return new MoyenPaiementResume(TypeMoyenPaiement.PRELEVEMENT, p.getId(), null, p.getLibelle(), p.getMontant(),
                p.getStatus() == Status.PAYE ? StatutMoyenPaiement.REGLE : StatutMoyenPaiement.ENCOURS, true,
                p.getDateEmission(), p.getDateOperation(), p.getDateValeur(), null, p.getBanque().getNom());
    }
}
