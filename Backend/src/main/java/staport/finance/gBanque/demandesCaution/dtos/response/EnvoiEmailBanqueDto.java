package staport.finance.gBanque.demandesCaution.dtos.response;

import java.time.Instant;

/** Courrier déjà envoyé à une banque pour un dossier. */
public record EnvoiEmailBanqueDto(Long id, Long banqueId, String banqueNom, String destinataires, String copies,
                                  String objet, String envoyePar, Instant envoyeLe) {
}
