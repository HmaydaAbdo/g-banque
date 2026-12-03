package staport.finance.gBanque.demandesCaution.dtos.response;

import java.util.List;

/**
 * Aperçu du courrier standard d'une caution, avant envoi. {@code destinatairesSuggeres} vient de la fiche de la banque,
 * {@code copiesSuggerees} de la configuration d'administration (secrétariat, Finance, Marchés) ; l'agent peut les modifier.
 */
public record ApercuCourrierDto(
        Long demandeId,
        Long banqueId,
        String banqueNom,
        String objet,
        String corpsHtml,
        List<String> piecesJointes,
        boolean dejaEnvoye,
        String destinatairesSuggeres,
        String copiesSuggerees,
        /** Courriers déjà envoyés pour cette demande, du plus récent au plus ancien. */
        List<EnvoiEmailBanqueDto> envois
) {
}
