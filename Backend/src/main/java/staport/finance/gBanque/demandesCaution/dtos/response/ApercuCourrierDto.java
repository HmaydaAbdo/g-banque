package staport.finance.gBanque.demandesCaution.dtos.response;

import java.util.List;

/** Aperçu du courrier standard destiné à une banque, avant envoi. */
public record ApercuCourrierDto(
        Long banqueId,
        String banqueNom,
        String objet,
        String corpsHtml,
        List<String> piecesJointes,
        int nombreCautions,
        boolean dejaEnvoye
) {
}
