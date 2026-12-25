package staport.finance.gBanque.leasing.endettement.services;

import staport.finance.gBanque.leasing.endettement.dto.EndettementLeasingDTO;
import staport.finance.gBanque.leasing.endettement.dto.PeriodeEndettementDTO;
import staport.finance.gBanque.reports.export.FormatExport;

import java.util.List;

public interface IEndettementLeasingService {

    /** Tableau mensuel de la période, précédé du cumul de l'année antérieure et suivi du total des mois. */
    EndettementLeasingDTO calculer(PeriodeEndettementDTO periode);

    /** Le même tableau en PDF ou en Excel, avec les colonnes de montants demandées (toutes par défaut). */
    byte[] exporter(PeriodeEndettementDTO periode, FormatExport format, List<String> colonnes);
}
