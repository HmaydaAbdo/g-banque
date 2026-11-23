package staport.finance.gBanque.demandesCaution.dtos.response;

import java.time.Instant;

/** Courrier déjà envoyé à une banque pour une caution (demande) d'un dossier. */
public record EnvoiEmailBanqueDto(Long id, Long demandeId, Long banqueId, String banqueNom, String destinataires,
                                  String copies, String objet, String envoyePar, Instant envoyeLe) {
}
