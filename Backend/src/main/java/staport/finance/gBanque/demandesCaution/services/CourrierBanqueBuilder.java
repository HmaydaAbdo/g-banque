package staport.finance.gBanque.demandesCaution.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.entities.ModeleStandardBanqueCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;
import staport.finance.gBanque.emails.PieceJointeEmail;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Courrier standard adressé à une banque pour une demande de caution validée par la DAF : objet, corps HTML construit à
 * partir des données de la banque et de la caution demandée, et le modèle (standard de la banque ou spécifique) en
 * pièce jointe. Pour une banque qui exige une demande remplie à la main (GBAN-96) et une demande à modèle standard, la
 * pièce jointe est le scan de la demande signée, à la place du modèle vierge. Le document interne de la demande reste interne : il n'est jamais joint.
 */
@Component
public class CourrierBanqueBuilder {

    /** Courrier prêt à être aperçu ou envoyé. */
    public record Courrier(String objet, String corpsHtml, List<PieceJointeEmail> piecesJointes) {
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * @param demande              caution destinée à cette banque
     * @param modeleStandard       modèle standard de la banque, null s'il n'en existe pas
     */
    public Courrier construire(Banque banque, DemandeCaution demande, ModeleStandardBanqueCaution modeleStandard) {
        List<PieceJointeEmail> pieces = new ArrayList<>();
        String modele;
        if (demande.exigeDemandeSignee()) {
            if (!demande.aDemandeSignee()) {
                throw new ValidationException("Joignez d'abord la demande " + banque.getNom() + " signée avant d'envoyer le courrier.");
            }
            String nom = "Demande-" + banque.getNom() + "-DC-" + demande.getId() + "-" + demande.getDemandeSigneeNomFichier();
            pieces.add(new PieceJointeEmail(nom, demande.getDemandeSigneeTypeContenu(), demande.getDemandeSigneeContenu()));
            modele = "Demande " + banque.getNom() + " remplie à la main et signée (" + demande.getDemandeSigneeNomFichier() + ")";
        } else if (demande.getModeleCaution() == ModeleCautionDemande.STANDARD) {
            if (modeleStandard == null) {
                throw new ValidationException("Aucun modèle standard n'est enregistré pour la banque " + banque.getNom()
                        + " : ajoutez-le dans « Modèles standards » avant d'envoyer le courrier.");
            }
            pieces.add(new PieceJointeEmail(modeleStandard.getNomFichier(), modeleStandard.getTypeContenu(), modeleStandard.getContenu()));
            modele = "Modèle standard de la banque (" + modeleStandard.getNomFichier() + ")";
        } else {
            String nom = "Modele-specifique-DC-" + demande.getId() + "-" + demande.getExempleNomFichier();
            pieces.add(new PieceJointeEmail(nom, demande.getExempleTypeContenu(), demande.getExempleContenu()));
            modele = "Modèle spécifique (" + demande.getExempleNomFichier() + ")";
        }
        String objet = "Staport — demande d'émission de caution — DC-" + demande.getId() + " — " + demande.getReferenceContexte();
        return new Courrier(objet, corps(banque, demande, modele), pieces);
    }

    private String corps(Banque banque, DemandeCaution d, String modele) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.FRANCE);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        StringBuilder html = new StringBuilder("<div style='font-family:Arial,sans-serif;color:#1f2933;line-height:1.5'>");
        html.append("<p>Bonjour,</p>");
        html.append("<p>Nous vous prions de bien vouloir émettre la caution suivante, selon le modèle joint.</p>");
        html.append("<table style='border-collapse:collapse;font-size:13px'>");
        ligne(html, "Référence", "DC-" + d.getId());
        ligne(html, "Numéro", echapper(d.getReferenceContexte()));
        if (d.getFournisseur() != null) {
            ligne(html, "Fournisseur", echapper(d.getFournisseur()));
        }
        ligne(html, "Objet ou marché", echapper(d.getNomMarche()));
        ligne(html, "Nature", d.getTypeCaution().libelleLong());
        ligne(html, "Bénéficiaire", echapper(d.getMaitreOuvrage()));
        ligne(html, "Montant", format.format(d.getMontantCaution()) + " MAD");
        ligne(html, "Date souhaitée de réception", d.getDateSouhaitee().format(DATE));
        html.append("</table>");
        html.append("<p><strong>Pièce jointe</strong></p><ul><li>").append(echapper(modele)).append("</li></ul>");
        html.append("<p>Banque destinataire : ").append(echapper(banque.getNom())).append(" — agence ").append(echapper(banque.getAgence()))
                .append(".</p><p>Cordialement,<br/>Staport — Direction financière</p></div>");
        return html.toString();
    }

    private static void ligne(StringBuilder html, String libelle, String valeur) {
        html.append("<tr><td style='padding:4px 12px 4px 0;color:#52606d'>").append(libelle)
                .append("</td><td style='padding:4px 0'><strong>").append(valeur).append("</strong></td></tr>");
    }

    private static String echapper(String texte) {
        if (texte == null) {
            return "";
        }
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
