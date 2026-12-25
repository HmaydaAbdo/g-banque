package staport.finance.gBanque.leasing.endettement.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.leasing.echeancesLeasing.enums.StatutEcheanceLeasing;
import staport.finance.gBanque.leasing.echeancesLeasing.repositories.EcheanceLeasingRepository;
import staport.finance.gBanque.leasing.endettement.dto.EndettementLeasingDTO;
import staport.finance.gBanque.leasing.endettement.dto.LigneEndettementDTO;
import staport.finance.gBanque.leasing.endettement.dto.PeriodeEndettementDTO;
import staport.finance.gBanque.reports.export.FormatExport;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Évolution mensuelle de l'endettement leasing (GBAN-101), calculée sur les contrats et échéances de G-Banque :
 * endettement du mois = endettement du mois précédent − prélèvement du mois + investissement du mois.
 */
@Service
@Transactional(readOnly = true)
public class EndettementLeasingService implements IEndettementLeasingService {

    private final EcheanceLeasingRepository echeanceRepository;
    private final EndettementLeasingExportService exportService;

    public EndettementLeasingService(EcheanceLeasingRepository echeanceRepository,
                                     EndettementLeasingExportService exportService) {
        this.echeanceRepository = echeanceRepository;
        this.exportService = exportService;
    }

    @Override
    public EndettementLeasingDTO calculer(PeriodeEndettementDTO periode) {
        if (periode.anneeFin() < periode.anneeDebut()) {
            throw new ValidationException("L'année de fin doit être supérieure ou égale à l'année de début.");
        }
        LocalDate debut = LocalDate.of(periode.anneeDebut(), 1, 1);
        LocalDate fin = LocalDate.of(periode.anneeFin(), 12, 31);

        LigneEndettementDTO cumul = cumul(debut.minusDays(1));
        Map<YearMonth, BigDecimal> prelevements = parMois(echeanceRepository.sumMontantTTCParMoisEcheance(debut, fin));
        Map<YearMonth, BigDecimal> investissements = parMois(echeanceRepository.sumMontantTTCParMoisDebutContrat(debut, fin));

        List<LigneEndettementDTO> mois = new ArrayList<>();
        BigDecimal endettement = cumul.endettement();
        BigDecimal totalPrelevement = BigDecimal.ZERO;
        BigDecimal totalInvestissement = BigDecimal.ZERO;
        for (YearMonth m = YearMonth.from(debut); !m.isAfter(YearMonth.from(fin)); m = m.plusMonths(1)) {
            BigDecimal prelevement = prelevements.getOrDefault(m, BigDecimal.ZERO);
            BigDecimal investissement = investissements.getOrDefault(m, BigDecimal.ZERO);
            endettement = endettement.subtract(prelevement).add(investissement);
            totalPrelevement = totalPrelevement.add(prelevement);
            totalInvestissement = totalInvestissement.add(investissement);
            mois.add(new LigneEndettementDTO(libelle(m), prelevement, investissement, endettement));
        }
        return new EndettementLeasingDTO(cumul, mois,
                new LigneEndettementDTO("Total " + libelle(periode), totalPrelevement, totalInvestissement, null));
    }

    @Override
    public byte[] exporter(PeriodeEndettementDTO periode, FormatExport format, List<String> colonnes) {
        return exportService.exporter(calculer(periode), libelle(periode), format, colonnes);
    }

    /** Position à la date donnée : seules les échéances réglées sont déduites des contrats commencés. */
    private LigneEndettementDTO cumul(LocalDate date) {
        BigDecimal investissement = echeanceRepository.sumMontantTTCContratsCommencesAu(date);
        BigDecimal prelevement = echeanceRepository.sumMontantTTCEchuContratsCommencesAu(date, StatutEcheanceLeasing.PAYE);
        return new LigneEndettementDTO("Cumul " + date.getYear(), prelevement, investissement,
                investissement.subtract(prelevement));
    }

    private static Map<YearMonth, BigDecimal> parMois(List<Object[]> lignes) {
        Map<YearMonth, BigDecimal> parMois = new HashMap<>();
        for (Object[] ligne : lignes) {
            parMois.put(YearMonth.of(((Number) ligne[0]).intValue(), ((Number) ligne[1]).intValue()), (BigDecimal) ligne[2]);
        }
        return parMois;
    }

    /** « Janvier 2026 ». */
    private static String libelle(YearMonth mois) {
        String nom = mois.getMonth().getDisplayName(TextStyle.FULL, Locale.FRENCH);
        return nom.substring(0, 1).toUpperCase(Locale.FRENCH) + nom.substring(1) + " " + mois.getYear();
    }

    /** « 2026 » ou « 2026 à 2028 ». */
    private static String libelle(PeriodeEndettementDTO periode) {
        return periode.anneeDebut().equals(periode.anneeFin())
                ? String.valueOf(periode.anneeDebut())
                : periode.anneeDebut() + " à " + periode.anneeFin();
    }
}
