package staport.finance.gBanque.demandesCaution.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.repositories.BanqueRepository;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.entities.NatureLigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.repositories.NatureLigneFonctionnelleRepository;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.EncoursCautionService;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.entities.LigneFonctionnelleSpecifique;
import staport.finance.gBanque.demandesCaution.dtos.response.DisponibiliteLigneDto;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Situation de la ligne de caution qu'une demande consommerait chez la banque choisie : plafond, encours, disponible
 * avant et après la demande. Les règles de résolution de la ligne et de calcul de l'encours sont celles du module
 * Cautions ({@link EncoursCautionService}) ; un dépassement est signalé mais n'est jamais bloquant.
 */
@Service
@Transactional(readOnly = true)
public class DisponibiliteLigneCautionService {

    private final EncoursCautionService encoursService;
    private final NatureLigneFonctionnelleRepository natureRepository;
    private final BanqueRepository banqueRepository;

    public DisponibiliteLigneCautionService(EncoursCautionService encoursService,
                                            NatureLigneFonctionnelleRepository natureRepository,
                                            BanqueRepository banqueRepository) {
        this.encoursService = encoursService;
        this.natureRepository = natureRepository;
        this.banqueRepository = banqueRepository;
    }

    /** Code de la nature de ligne fonctionnelle consommée par un type de caution demandé. */
    public static String codeNature(TypeCautionDemande type) {
        return switch (type) {
            case DEFINITIVE -> NatureLigneFonctionnelleService.CAUT_DEF_CODE;
            case PROVISOIRE -> NatureLigneFonctionnelleService.CAUT_PROV_CODE;
            case AVANCE -> NatureLigneFonctionnelleService.CAUT_REST_ACOMP_CODE;
            case RETENUE_GARANTIE -> NatureLigneFonctionnelleService.CAUT_RET_GAR_CODE;
            case DIVERSE -> NatureLigneFonctionnelleService.CAUT_DIV_CODE;
        };
    }

    /**
     * Une ligne de résultat par demande qui a une banque. Les demandes sont examinées dans l'ordre reçu : le montant de
     * chacune réduit le disponible de la suivante lorsqu'elles consomment la même ligne.
     */
    public List<DisponibiliteLigneDto> calculer(List<DemandeCaution> demandes, Map<Long, Long> banqueParDemande) {
        LocalDate aujourdhui = LocalDate.now();
        Map<String, BigDecimal> dejaConsomme = new HashMap<>();
        List<DisponibiliteLigneDto> resultats = new ArrayList<>();
        for (DemandeCaution demande : demandes) {
            Long banqueId = banqueParDemande.get(demande.getId());
            if (banqueId == null) {
                continue;
            }
            Banque banque = banqueRepository.findById(banqueId)
                    .orElseThrow(() -> new ResourceNotFoundException("Banque introuvable : " + banqueId));
            resultats.add(calculerUne(demande, banque, aujourdhui, dejaConsomme));
        }
        return resultats;
    }

    private DisponibiliteLigneDto calculerUne(DemandeCaution demande, Banque banque, LocalDate date,
                                              Map<String, BigDecimal> dejaConsomme) {
        NatureLigneFonctionnelle nature = natureRepository.findByCode(codeNature(demande.getTypeCaution())).orElse(null);
        String libelle = nature == null ? codeNature(demande.getTypeCaution()) : nature.getLabel();
        EncoursCautionService.LigneConsommee ligne = nature == null ? null
                : encoursService.resoudre(banque.getId(), nature, demande.getMarche());
        if (ligne == null || ligne.estVide()) {
            return new DisponibiliteLigneDto(demande.getId(), banque.getId(), banque.getNom(), false, null, libelle,
                    null, null, null, demande.getMontantCaution(), null, false,
                    "Aucune ligne « " + libelle + " » active chez " + banque.getNom()
                            + " : le plafond ne peut pas être contrôlé.");
        }
        String cle;
        String typeLigne;
        BigDecimal plafond;
        BigDecimal encours;
        LigneFonctionnelleSpecifique specifique = ligne.specifique();
        if (specifique != null) {
            cle = "S" + specifique.getId();
            typeLigne = "SPECIFIQUE";
            plafond = specifique.getPlafond();
            encours = encoursService.encoursSpecifique(specifique, date);
        } else {
            LigneFonctionnelle affichee = ligne.generaleAffichee();
            cle = "G" + affichee.getId();
            typeLigne = "GENERALE";
            plafond = affichee.getPlafond();
            encours = encoursService.encoursGenerale(affichee, date);
        }
        plafond = plafond == null ? BigDecimal.ZERO : plafond;
        BigDecimal avant = plafond.subtract(encours).subtract(dejaConsomme.getOrDefault(cle, BigDecimal.ZERO));
        BigDecimal apres = avant.subtract(demande.getMontantCaution());
        dejaConsomme.merge(cle, demande.getMontantCaution(), BigDecimal::add);
        boolean depassement = apres.signum() < 0;
        String message = depassement
                ? "Dépassement de " + apres.negate().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
                + " MAD du plafond de la ligne (" + libelle + " chez " + banque.getNom() + "). Vous pouvez poursuivre."
                : null;
        return new DisponibiliteLigneDto(demande.getId(), banque.getId(), banque.getNom(), true, typeLigne, libelle,
                plafond, encours, avant, demande.getMontantCaution(), apres, depassement, message);
    }
}
