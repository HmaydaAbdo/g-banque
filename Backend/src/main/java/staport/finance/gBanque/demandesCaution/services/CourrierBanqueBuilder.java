package staport.finance.gBanque.demandesCaution.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.entities.DossierSignature;
import staport.finance.gBanque.demandesCaution.entities.ModeleStandardBanqueCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;
import staport.finance.gBanque.emails.PieceJointeEmail;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Courrier standard adressé à une banque pour les cautions d'un dossier de signature : objet, corps HTML construit à
 * partir des données de la banque et des cautions demandées, et pièces jointes (demande signée, modèles).
 */
@Component
public class CourrierBanqueBuilder {

    /** Courrier prêt à être aperçu ou envoyé. */
    public record Courrier(String objet, String corpsHtml, List<PieceJointeEmail> piecesJointes) {
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * @param demandes             cautions du dossier destinées à cette banque (au moins une)
     * @param modeleStandard       modèle standard de la banque, null s'il n'en existe pas
     */
    public Courrier construire(DossierSignature dossier, Banque banque, List<DemandeCaution> demandes,
                               ModeleStandardBanqueCaution modeleStandard) {
        if (dossier.getScanSigneContenu() == null) {
            throw new ValidationException("Le document signé par la DT et la DAF n'est pas encore déposé.");
        }
        List<PieceJointeEmail> pieces = new ArrayList<>();
        pieces.add(new PieceJointeEmail(dossier.getScanSigneNom(), dossier.getScanSigneType(), dossier.getScanSigneContenu()));
        boolean standardUtilise = false;
        List<String> nomsModeles = new ArrayList<>();
        for (DemandeCaution demande : demandes) {
            if (demande.getModeleCaution() == ModeleCautionDemande.STANDARD) {
                standardUtilise = true;
            } else {
                String nom = "Modele-specifique-DC-" + demande.getId() + "-" + demande.getExempleNomFichier();
                pieces.add(new PieceJointeEmail(nom, demande.getExempleTypeContenu(), demande.getExempleContenu()));
                nomsModeles.add("DC-" + demande.getId() + " : modèle spécifique (" + demande.getExempleNomFichier() + ")");
            }
        }
        if (standardUtilise) {
            if (modeleStandard == null) {
                throw new ValidationException("Aucun modèle standard n'est enregistré pour la banque " + banque.getNom()
                        + " : ajoutez-le dans « Modèles standards » avant d'envoyer le courrier.");
            }
            pieces.add(new PieceJointeEmail(modeleStandard.getNomFichier(), modeleStandard.getTypeContenu(),
                    modeleStandard.getContenu()));
            nomsModeles.add(0, "Modèle standard de la banque (" + modeleStandard.getNomFichier() + ")");
        }
        String objet = "Staport — demande d'émission de " + demandes.size() + " caution"
                + (demandes.size() > 1 ? "s" : "") + " — dossier DS-" + dossier.getId();
        return new Courrier(objet, corps(dossier, banque, demandes, nomsModeles), pieces);
    }

    private String corps(DossierSignature dossier, Banque banque, List<DemandeCaution> demandes, List<String> nomsModeles) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.FRANCE);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        BigDecimal total = BigDecimal.ZERO;
        StringBuilder html = new StringBuilder("<div style='font-family:Arial,sans-serif;color:#1f2933;line-height:1.5'>");
        html.append("<p>Bonjour,</p>");
        html.append("<p>Nous vous prions de bien vouloir émettre ").append(demandes.size() == 1 ? "la caution suivante" : "les "
                + demandes.size() + " cautions suivantes").append(" au profit de nos maîtres d'ouvrage, selon la demande signée ci-jointe (dossier DS-")
                .append(dossier.getId()).append(") et le modèle joint.</p>");
        html.append("<table style='border-collapse:collapse;width:100%;font-size:13px'><thead><tr style='background:#163a63;color:#fff'>")
                .append("<th style='padding:6px;text-align:left'>Réf.</th><th style='padding:6px;text-align:left'>Numéro · objet ou marché</th>")
                .append("<th style='padding:6px;text-align:left'>Nature</th><th style='padding:6px;text-align:left'>Bénéficiaire</th>")
                .append("<th style='padding:6px;text-align:right'>Montant (MAD)</th><th style='padding:6px;text-align:left'>Date souhaitée</th></tr></thead><tbody>");
        for (DemandeCaution d : demandes) {
            total = total.add(d.getMontantCaution());
            html.append("<tr><td style='padding:6px;border-bottom:1px solid #d3dce4'>DC-").append(d.getId()).append("</td>")
                    .append("<td style='padding:6px;border-bottom:1px solid #d3dce4'><strong>").append(echapper(d.getReferenceContexte()))
                    .append("</strong><br/>").append(echapper(d.getNomMarche())).append("</td>")
                    .append("<td style='padding:6px;border-bottom:1px solid #d3dce4'>").append(nature(d.getTypeCaution())).append("</td>")
                    .append("<td style='padding:6px;border-bottom:1px solid #d3dce4'>").append(echapper(d.getMaitreOuvrage())).append("</td>")
                    .append("<td style='padding:6px;border-bottom:1px solid #d3dce4;text-align:right'>").append(format.format(d.getMontantCaution())).append("</td>")
                    .append("<td style='padding:6px;border-bottom:1px solid #d3dce4'>").append(d.getDateSouhaitee().format(DATE)).append("</td></tr>");
        }
        html.append("</tbody><tfoot><tr><td colspan='4' style='padding:6px;font-weight:bold'>Total</td><td style='padding:6px;text-align:right;font-weight:bold'>")
                .append(format.format(total)).append("</td><td></td></tr></tfoot></table>");
        html.append("<p><strong>Pièces jointes</strong></p><ul><li>Demande d'émission signée par la Direction technique et la Direction financière</li>");
        for (String modele : nomsModeles) {
            html.append("<li>").append(echapper(modele)).append("</li>");
        }
        html.append("</ul><p>Banque destinataire : ").append(echapper(banque.getNom())).append(" — agence ").append(echapper(banque.getAgence()))
                .append(".</p><p>Cordialement,<br/>Staport — Direction financière</p></div>");
        return html.toString();
    }

    private static String nature(TypeCautionDemande type) {
        return switch (type) {
            case PROVISOIRE -> "Caution provisoire";
            case DEFINITIVE -> "Caution définitive";
            case AVANCE -> "Restitution d'avance";
            case RETENUE_GARANTIE -> "Retenue de garantie";
        };
    }

    private static String echapper(String texte) {
        if (texte == null) {
            return "";
        }
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
