package staport.finance.gBanque.demandesCaution.dtos.response;

import java.time.Instant;

/** Scan déposé sur un dossier de signature (le contenu se télécharge à part). */
public record ScanDossierDto(String nomFichier, String typeContenu, String deposePar, Instant deposeLe) {
}
