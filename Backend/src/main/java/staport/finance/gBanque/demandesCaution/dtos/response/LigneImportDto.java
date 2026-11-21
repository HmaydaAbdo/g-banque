package staport.finance.gBanque.demandesCaution.dtos.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Ligne du fichier d'import, convertie et nettoyée. {@code ligne} est le numéro de la ligne dans la
 * feuille Excel ; {@code corrections} liste les nettoyages appliqués automatiquement ; {@code doublon}
 * est nul lorsque rien n'existe déjà pour cette référence.
 */
public record LigneImportDto(
        int ligne,
        String numeroAppelOffres,
        String objet,
        BigDecimal budget,
        String villeExecution,
        LocalDate dateOuverture,
        String maitreOuvrage,
        BigDecimal montantDemande,
        LocalDate dateSouhaitee,
        List<AnomalieImportDto> anomalies,
        List<String> corrections,
        DoublonImportDto doublon
) {
}
