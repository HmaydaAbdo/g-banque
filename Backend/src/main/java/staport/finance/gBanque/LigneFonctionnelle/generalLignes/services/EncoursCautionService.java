package staport.finance.gBanque.LigneFonctionnelle.generalLignes.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.entities.NatureLigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.repositories.LigneFonctionnelleRepository;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.entities.LigneFonctionnelleSpecifique;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.services.LigneFonctionnelleSpecifiqueReader;
import staport.finance.gBanque.cautions.entities.Caution;
import staport.finance.gBanque.cautions.services.CautionReader;
import staport.finance.gBanque.marches.entities.Marche;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Encours des lignes fonctionnelles de caution : somme des montants des cautions qui consomment la ligne.
 *
 * <p>Règles métier (voir {@code docs/modules/README.md}, chapitre Cautions) :
 * <ul>
 *   <li>une caution consomme une seule ligne : la ligne <b>spécifique</b> de son marché et de sa nature si elle existe,
 *       sinon la ligne <b>générale</b> de sa banque et de sa nature qui liste son marché, sinon la ligne générale de sa
 *       banque et de sa nature sans marché ;</li>
 *   <li>une caution sans marché (provisoire) consomme la ligne générale de sa banque et de sa nature, sans marché de
 *       préférence ;</li>
 *   <li>une sous-ligne n'a qu'un encours interne : la caution consomme aussi la ligne mère, qui porte l'encours affiché ;</li>
 *   <li>à la date D, une caution mobilise le plafond si elle est prise à D ou avant, et sans main levée ou avec une
 *       main levée postérieure à D.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class EncoursCautionService {

    /** Ligne consommée par une caution : générale ou spécifique, jamais les deux. */
    public record LigneConsommee(LigneFonctionnelle generale, LigneFonctionnelleSpecifique specifique) {

        public boolean estVide() {
            return generale == null && specifique == null;
        }

        /** Ligne dont le plafond et le disponible s'affichent : la mère pour une sous-ligne, sinon la ligne elle-même. */
        public LigneFonctionnelle generaleAffichee() {
            if (generale == null) {
                return null;
            }
            return generale.getLigneMere() != null ? generale.getLigneMere() : generale;
        }
    }

    private final LigneFonctionnelleRepository ligneRepository;
    private final LigneFonctionnelleSpecifiqueReader specifiqueReader;
    private final CautionReader cautionReader;

    public EncoursCautionService(LigneFonctionnelleRepository ligneRepository,
                                 LigneFonctionnelleSpecifiqueReader specifiqueReader,
                                 CautionReader cautionReader) {
        this.ligneRepository = ligneRepository;
        this.specifiqueReader = specifiqueReader;
        this.cautionReader = cautionReader;
    }

    /** Ligne que consommerait (ou consomme) une caution de cette banque, nature et marché ; vide si aucune ligne active. */
    public LigneConsommee resoudre(Long banqueId, NatureLigneFonctionnelle nature, Marche marche) {
        return new Contexte().resoudre(banqueId, nature, marche);
    }

    /**
     * Date de consultation de l'encours : aujourd'hui par défaut, jamais dans le futur.
     *
     * @throws IllegalArgumentException si la date est postérieure à aujourd'hui
     */
    public LocalDate resoudreDateConsultation(LocalDate dateReference) {
        LocalDate aujourdhui = LocalDate.now();
        if (dateReference == null) {
            return aujourdhui;
        }
        if (dateReference.isAfter(aujourdhui)) {
            throw new IllegalArgumentException("La date de consultation (" + dateReference
                    + ") ne peut pas être postérieure à aujourd'hui. Choisissez la date du jour ou une date passée.");
        }
        return dateReference;
    }

    /** Encours d'une ligne générale (ou d'une ligne mère, qui inclut ses sous-lignes) à la date donnée. */
    public BigDecimal encoursGenerale(LigneFonctionnelle ligne, LocalDate date) {
        return total(cautionsGenerale(ligne, date));
    }

    /** Encours d'une ligne spécifique (un marché, une nature) à la date donnée. */
    public BigDecimal encoursSpecifique(LigneFonctionnelleSpecifique ligne, LocalDate date) {
        return total(cautionsSpecifique(ligne, date));
    }

    /** Cautions qui composent l'encours d'une ligne générale (sous-lignes incluses pour une ligne mère) à la date donnée. */
    public List<Caution> cautionsGenerale(LigneFonctionnelle ligne, LocalDate date) {
        Contexte contexte = new Contexte();
        Long ligneId = ligne.getId();
        return cautionReader.findMobilisantesALaDate(ligne.getBanque().getId(), date).stream()
                .filter(c -> {
                    LigneFonctionnelle consommee = contexte.resoudre(c).generale();
                    return consommee != null && (ligneId.equals(consommee.getId())
                            || (consommee.getLigneMere() != null && ligneId.equals(consommee.getLigneMere().getId())));
                })
                .toList();
    }

    /** Cautions qui composent l'encours d'une ligne spécifique à la date donnée. */
    public List<Caution> cautionsSpecifique(LigneFonctionnelleSpecifique ligne, LocalDate date) {
        Contexte contexte = new Contexte();
        Long ligneId = ligne.getId();
        return cautionReader.findMobilisantesALaDate(ligne.getMarche().getBanque().getId(), date).stream()
                .filter(c -> {
                    LigneFonctionnelleSpecifique consommee = contexte.resoudre(c).specifique();
                    return consommee != null && ligneId.equals(consommee.getId());
                })
                .toList();
    }

    private static BigDecimal total(List<Caution> cautions) {
        return cautions.stream().map(Caution::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Résolution avec mémoire : une seule lecture par couple banque + nature ou marché + nature pour un même calcul. */
    private final class Contexte {

        private final Map<String, List<LigneFonctionnelle>> generales = new HashMap<>();
        private final Map<String, Optional<LigneFonctionnelleSpecifique>> specifiques = new HashMap<>();

        LigneConsommee resoudre(Caution caution) {
            return resoudre(caution.getBanque().getId(), caution.getNature(), caution.getMarche());
        }

        LigneConsommee resoudre(Long banqueId, NatureLigneFonctionnelle nature, Marche marche) {
            List<LigneFonctionnelle> lignes = generales.computeIfAbsent(banqueId + ":" + nature.getId(),
                    cle -> ligneRepository.findActivesByBanqueAndNature(banqueId, nature.getId()).stream()
                            .sorted(java.util.Comparator.comparing(LigneFonctionnelle::getId)).toList());
            if (marche != null) {
                Optional<LigneFonctionnelleSpecifique> specifique = specifiques.computeIfAbsent(
                        marche.getId() + ":" + nature.getId(), cle -> specifiqueReader.findActiveSansVerrou(marche, nature));
                if (specifique.isPresent()) {
                    return new LigneConsommee(null, specifique.get());
                }
                Optional<LigneFonctionnelle> listant = lignes.stream()
                        .filter(l -> l.getMarches().stream().anyMatch(m -> m.getId().equals(marche.getId())))
                        .findFirst();
                if (listant.isPresent()) {
                    return new LigneConsommee(listant.get(), null);
                }
            }
            Optional<LigneFonctionnelle> sansMarche = lignes.stream().filter(l -> l.getMarches().isEmpty()).findFirst();
            if (sansMarche.isPresent()) {
                return new LigneConsommee(sansMarche.get(), null);
            }
            // Caution sans marché : à défaut de ligne sans marché, la ligne générale de la banque et de la nature.
            if (marche == null && !lignes.isEmpty()) {
                return new LigneConsommee(lignes.get(0), null);
            }
            return new LigneConsommee(null, null);
        }
    }
}
