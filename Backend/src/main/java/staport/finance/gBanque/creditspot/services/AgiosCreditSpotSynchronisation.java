package staport.finance.gBanque.creditspot.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.Agios.service.AgiosCreditSpotService;
import staport.finance.gBanque.creditspot.entities.CreditSpot;

/**
 * Tient à jour les agios des remboursements d'un crédit spot (GBAN-70). Appelée dans la transaction de chaque opération qui
 * change le calcul : validation, modification ou annulation de la transaction d'un déblocage ou d'un remboursement, et
 * modification du taux du crédit. Tous les remboursements payés du crédit sont recalculés ensemble, dans l'ordre « premier
 * débloqué, premier remboursé » : l'agios qui manque est créé, celui qui n'est pas rapproché est recalculé, celui qui est
 * rapproché reste figé. Une chronologie impossible fait échouer l'opération entière.
 */
@Component
public class AgiosCreditSpotSynchronisation {

    private final CreditSpotAgiosReader reader;
    private final AgiosCreditSpotService agiosService;

    public AgiosCreditSpotSynchronisation(CreditSpotAgiosReader reader, AgiosCreditSpotService agiosService) {
        this.reader = reader;
        this.agiosService = agiosService;
    }

    /** Recalcule les agios de tous les remboursements payés du crédit. */
    public void recalculer(CreditSpot credit) {
        reader.calculer(credit).values().forEach(calcul -> {
            var donnees = new AgiosCreditSpotService.Donnees(credit.getId(), credit.getBanque(), credit.getTauxAnnuel(), calcul);
            if (agiosService.existe(calcul.remboursement().id())) {
                agiosService.recalculer(donnees);
            } else {
                agiosService.creer(donnees);
            }
        });
    }

    /** Supprime l'agios du remboursement dont la transaction est annulée (refusé s'il est rapproché). */
    public void supprimerAgios(Long remboursementId) {
        agiosService.supprimerSiNonFacture(new AgiosCreditSpotService.ReferenceRemboursement(remboursementId));
    }
}
