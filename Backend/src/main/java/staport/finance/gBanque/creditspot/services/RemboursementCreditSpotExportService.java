package staport.finance.gBanque.creditspot.services;

import org.springframework.stereotype.Service;
import staport.finance.gBanque.creditspot.dtos.response.RemboursementCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Export PDF et Excel de la liste des remboursements de crédit spot, par le moteur d'export commun (charte, choix des colonnes). */
@Service
public class RemboursementCreditSpotExportService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code REMBOURSEMENT_CREDIT_SPOT_COLONNES_EXPORT} du frontend. Un crédit n'a pas de nom propre : il se reconnaît à son plafond et à sa période. */
    static final List<ColonneExport<RemboursementCreditSpotResponseDto>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("banque", "Banque", 12f, RemboursementCreditSpotResponseDto::banqueNom),
            ColonneExport.texte("credit", "Crédit", 18f, d -> MontantFormatter.format(d.creditPlafond()) + " DH • "
                    + date(d.creditDateDebut()) + " au " + date(d.creditDateFin())),
            ColonneExport.texte("libelle", "Libellé", 14f, RemboursementCreditSpotResponseDto::libelle),
            ColonneExport.montant("montant", "Montant (DH)", 10f, RemboursementCreditSpotResponseDto::montant, d -> Ton.ROUGE),
            ColonneExport.montant("agiosTtc", "Agios TTC (DH)", 9f, RemboursementCreditSpotResponseDto::agiosTtc, d -> Ton.ROUGE),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, RemboursementCreditSpotResponseDto::dateEmission),
            ColonneExport.statut("statut", "Statut", 7f, d -> d.statut() == null ? null : d.statut() == StatutRemboursementCreditSpot.PAYE ? "Payé" : "Prévu",
                    d -> d.statut() == StatutRemboursementCreditSpot.PAYE ? Ton.VERT : Ton.ROUGE),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, RemboursementCreditSpotResponseDto::dateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, RemboursementCreditSpotResponseDto::dateValeur),
            ColonneExport.texte("observation", "Observation", 14f, RemboursementCreditSpotResponseDto::observation));

    private final TableauExportService tableauExportService;

    public RemboursementCreditSpotExportService(TableauExportService tableauExportService) {
        this.tableauExportService = tableauExportService;
    }

    public byte[] exporter(List<RemboursementCreditSpotResponseDto> lignes, FormatExport format, List<String> colonnes) {
        TableauExport<RemboursementCreditSpotResponseDto> export = new TableauExport<>("Remboursements de crédit spot", "Remboursements", "remboursement(s)", List.of(), lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private static String date(LocalDate date) {
        return date == null ? MontantFormatter.MONTANT_ABSENT : date.format(DATE_FMT);
    }
}
