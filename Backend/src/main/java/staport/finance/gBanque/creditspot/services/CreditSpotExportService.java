package staport.finance.gBanque.creditspot.services;

import org.springframework.stereotype.Service;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Export PDF et Excel de la liste des crédits spot, par le moteur d'export commun (charte, choix des colonnes).
 * L'encours et le disponible sont ceux de la date consultée ; le rappel des filtres la mentionne, ainsi que la vue
 * « payé uniquement » (GBAN-71).
 */
@Service
public class CreditSpotExportService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code CREDIT_SPOT_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<CreditSpotResponseDto>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("banque", "Banque", 18f, CreditSpotResponseDto::banqueNom),
            ColonneExport.montant("plafond", "Plafond (DH)", 12f, CreditSpotResponseDto::plafond),
            ColonneExport.montant("encours", "Encours (DH)", 12f, CreditSpotResponseDto::encours),
            ColonneExport.montant("disponible", "Disponible (DH)", 12f, CreditSpotResponseDto::disponible,
                    c -> Ton.duSigne(c.disponible())),
            ColonneExport.centre("tauxAnnuel", "Taux annuel (%)", 8f,
                    c -> c.tauxAnnuel() != null ? c.tauxAnnuel().stripTrailingZeros().toPlainString() : null),
            ColonneExport.date("dateDebut", "Début", 8f, CreditSpotResponseDto::dateDebut),
            ColonneExport.date("dateFin", "Fin", 8f, CreditSpotResponseDto::dateFin),
            ColonneExport.statut("statut", "Statut", 7f, c -> c.statut() == null ? null : c.statut() == StatutCreditSpot.ACTIF ? "Actif" : "Archivé",
                    c -> c.statut() == StatutCreditSpot.ACTIF ? Ton.VERT : Ton.ROUGE));

    private final TableauExportService tableauExportService;

    public CreditSpotExportService(TableauExportService tableauExportService) {
        this.tableauExportService = tableauExportService;
    }

    /** Rappel des filtres : date de consultation si elle est passée, vue « payé uniquement » si elle est choisie. */
    static List<String> filtres(LocalDate date, boolean payeSeulement) {
        List<String> filtres = new ArrayList<>();
        if (date.isBefore(LocalDate.now())) filtres.add("Encours au " + date.format(DATE_FMT));
        if (payeSeulement) filtres.add("Opérations payées uniquement");
        return filtres;
    }

    public byte[] exporter(List<CreditSpotResponseDto> credits, LocalDate date, boolean payeSeulement,
                           FormatExport format, List<String> colonnes) {
        TableauExport<CreditSpotResponseDto> export = new TableauExport<>("Crédits spot", "Crédits spot", "crédit(s)",
                filtres(date, payeSeulement), credits);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }
}
