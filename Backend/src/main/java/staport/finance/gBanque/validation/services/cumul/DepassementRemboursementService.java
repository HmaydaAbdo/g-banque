package staport.finance.gBanque.validation.services.cumul;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.transactions.enums.TransactionSource;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dépassement du cumul des remboursements sur les déblocages (GBAN-40), calculé à l'affichage et jamais stocké : la
 * confirmation du dépassement ne laisse aucune trace en base, c'est cet avertissement qui le garde visible.
 *
 * <ul>
 *   <li><b>Ligne de remboursement payée</b> : sa part de dépassement. Les remboursements payés du marché sont pris dans
 *       l'ordre chronologique (date de valeur, puis numéro) ; une ligne porte la part de son montant qui, une fois cumulée,
 *       dépasse les déblocages payés (jamais plus que son montant). Les lignes d'avant n'ont rien.</li>
 *   <li><b>Remboursement PREVU</b> (récapitulatif) : le dépassement que sa validation provoquerait maintenant.</li>
 *   <li><b>Marché</b> : somme, sur les trois sources, de l'excédent de leurs remboursements payés sur leurs déblocages
 *       payés — le contrôle GBAN-40 se fait source par source.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class DepassementRemboursementService {

    private final Map<TransactionSource, CumulRemboursementSource> sources;

    public DepassementRemboursementService(List<CumulRemboursementSource> sources) {
        this.sources = sources.stream().collect(Collectors.toMap(
                CumulRemboursementSource::source, Function.identity(), (a, b) -> {
                    throw new IllegalStateException(
                            "Deux CumulRemboursementSource enregistrées pour la même source: " + a.source());
                }, LinkedHashMap::new));
    }

    /** Sources soumises au contrôle du cumul (celles qui ont un déblocage et un remboursement). */
    public Collection<TransactionSource> sourcesSuivies() {
        return sources.keySet();
    }

    /** Part de dépassement de chaque remboursement payé des marchés donnés, pour une source (clé : numéro de ligne ; absent = aucune). */
    public Map<Long, BigDecimal> partsParLigne(TransactionSource source, Collection<Marche> marches) {
        CumulRemboursementSource cumul = sources.get(source);
        Map<Long, BigDecimal> parts = new HashMap<>();
        if (cumul == null) {
            return parts;
        }
        for (Marche marche : marches.stream().distinct().toList()) {
            BigDecimal deblocages = cumul.deblocagesPayes(marche);
            BigDecimal cumule = BigDecimal.ZERO;
            for (LigneRemboursement ligne : cumul.remboursementsPayes(marche)) {
                cumule = cumule.add(ligne.montant());
                BigDecimal part = partDepassement(deblocages, cumule, ligne.montant());
                if (part.signum() > 0) {
                    parts.put(ligne.id(), part);
                }
            }
        }
        return parts;
    }

    /** Dépassement que provoquerait la validation de chacun de ces remboursements PREVU (clé : numéro de ligne ; absent = aucun). */
    public Map<Long, BigDecimal> depassementsPrevus(TransactionSource source, Collection<Long> ids) {
        CumulRemboursementSource cumul = sources.get(source);
        Map<Long, BigDecimal> resultat = new HashMap<>();
        if (cumul == null || ids.isEmpty()) {
            return resultat;
        }
        Map<Long, BigDecimal[]> cumulsParMarche = new HashMap<>();
        for (RemboursementPrevu prevu : cumul.remboursementsPrevus(ids).values()) {
            BigDecimal[] deblocagesEtRembourse = cumulsParMarche.computeIfAbsent(prevu.marche().getId(), k -> new BigDecimal[]{
                    cumul.deblocagesPayes(prevu.marche()),
                    cumul.remboursementsPayes(prevu.marche()).stream()
                            .map(LigneRemboursement::montant).reduce(BigDecimal.ZERO, BigDecimal::add)});
            BigDecimal part = partDepassement(deblocagesEtRembourse[0],
                    deblocagesEtRembourse[1].add(prevu.montant()), prevu.montant());
            if (part.signum() > 0) {
                resultat.put(prevu.id(), part);
            }
        }
        return resultat;
    }

    /** Dépassement total de chaque marché donné (clé : numéro du marché ; absent = aucun). */
    public Map<Long, BigDecimal> depassementsMarches(Collection<Marche> marches) {
        Map<Long, BigDecimal> totaux = new HashMap<>();
        for (Marche marche : marches.stream().distinct().toList()) {
            BigDecimal total = BigDecimal.ZERO;
            for (CumulRemboursementSource cumul : sources.values()) {
                BigDecimal rembourse = cumul.remboursementsPayes(marche).stream()
                        .map(LigneRemboursement::montant).reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal excedent = rembourse.subtract(cumul.deblocagesPayes(marche));
                if (excedent.signum() > 0) {
                    total = total.add(excedent);
                }
            }
            if (total.signum() > 0) {
                totaux.put(marche.getId(), total);
            }
        }
        return totaux;
    }

    /** Part de {@code montant} qui, une fois le remboursement cumulé à {@code cumulApres}, dépasse les déblocages (0 ≤ part ≤ montant). */
    private static BigDecimal partDepassement(BigDecimal deblocages, BigDecimal cumulApres, BigDecimal montant) {
        BigDecimal part = cumulApres.subtract(deblocages).min(montant);
        return part.signum() > 0 ? part : BigDecimal.ZERO;
    }
}
