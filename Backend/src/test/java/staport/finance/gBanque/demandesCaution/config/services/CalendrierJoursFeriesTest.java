package staport.finance.gBanque.demandesCaution.config.services;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFerieDto;
import staport.finance.gBanque.demandesCaution.enums.StatutJourFerie;
import staport.finance.gBanque.demandesCaution.enums.TypeFeteFeriee;
import staport.finance.gBanque.demandesCaution.services.DateSouhaiteeRegle;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** GBAN-82 : calendrier des jours fériés (fêtes civiles, fêtes religieuses estimées ou confirmées, jours ajoutés). */
class CalendrierJoursFeriesTest {

    private static final CalendrierJoursFeries.Fete TRONE =
            new CalendrierJoursFeries.Fete(5L, "Fête du Trône", TypeFeteFeriee.CIVILE, 7, 30, 1, true, 5);
    private static final CalendrierJoursFeries.Fete FITR =
            new CalendrierJoursFeries.Fete(12L, "Aïd Al Fitr", TypeFeteFeriee.RELIGIEUSE, 10, 1, 2, true, 12);
    /** Aïd Al Fitr de l'an 1448 de l'hégire, qui tombe en mars 2027. */
    private static final int AN_1448 = 1448;

    private static CalendrierJoursFeries calendrier() {
        return CalendrierJoursFeries.of(List.of(TRONE, FITR), List.of(), List.of());
    }

    /** Aïd Al Fitr 1448 confirmé : premier jour annoncé le 10/03/2027 au lieu du 09/03 estimé. */
    private static CalendrierJoursFeries fitrConfirme() {
        return CalendrierJoursFeries.of(List.of(TRONE, FITR),
                List.of(new CalendrierJoursFeries.Confirmation(FITR.id(), AN_1448, LocalDate.of(2027, 3, 10))), List.of());
    }

    @Test
    @DisplayName("Fête civile à date fixe, fête religieuse estimée sur 2 jours par le calendrier hégirien")
    void civileEtReligieuseEstimee() {
        List<JourFerieDto> jours = calendrier().joursDeLAnnee(2027);

        assertThat(jours).extracting(JourFerieDto::date, JourFerieDto::libelle, JourFerieDto::statut).containsExactly(
                org.assertj.core.groups.Tuple.tuple(LocalDate.of(2027, 3, 9), "Aïd Al Fitr (1er jour)", StatutJourFerie.ESTIMEE),
                org.assertj.core.groups.Tuple.tuple(LocalDate.of(2027, 3, 10), "Aïd Al Fitr (2e jour)", StatutJourFerie.ESTIMEE),
                org.assertj.core.groups.Tuple.tuple(LocalDate.of(2027, 7, 30), "Fête du Trône", StatutJourFerie.AUTOMATIQUE));
        assertThat(jours.get(0).anneeHegire()).isEqualTo(AN_1448);
        assertThat(jours.get(0).premierJourEstime()).isEqualTo(LocalDate.of(2027, 3, 9));
    }

    @Test
    @DisplayName("Une date confirmée remplace l'estimation de cette année de l'hégire")
    void confirmation() {
        CalendrierJoursFeries confirme = fitrConfirme();

        assertThat(confirme.estFerie(LocalDate.of(2027, 3, 9))).isFalse();
        assertThat(confirme.estFerie(LocalDate.of(2027, 3, 10))).isTrue();
        assertThat(confirme.estFerie(LocalDate.of(2027, 3, 11))).isTrue();
        assertThat(confirme.joursDeLAnnee(2027).get(0).statut()).isEqualTo(StatutJourFerie.CONFIRMEE);
        assertThat(confirme.joursDeLAnnee(2027).get(0).premierJourEstime()).isEqualTo(LocalDate.of(2027, 3, 9));
    }

    @Test
    @DisplayName("Durée réglable, fête désactivée ignorée, jour ponctuel ajouté")
    void reglagesEtPonctuel() {
        CalendrierJoursFeries regle = CalendrierJoursFeries.of(List.of(
                new CalendrierJoursFeries.Fete(5L, "Fête du Trône", TypeFeteFeriee.CIVILE, 7, 30, 1, false, 5),
                new CalendrierJoursFeries.Fete(12L, "Aïd Al Fitr", TypeFeteFeriee.RELIGIEUSE, 10, 1, 3, true, 12)),
                List.of(), List.of());
        assertThat(regle.estFerie(LocalDate.of(2027, 3, 11))).isTrue();
        assertThat(regle.estFerie(LocalDate.of(2027, 7, 30))).isFalse();

        CalendrierJoursFeries avecPont = CalendrierJoursFeries.of(List.of(TRONE, FITR), List.of(),
                List.of(new CalendrierJoursFeries.Ponctuel(7L, LocalDate.of(2027, 12, 31), "Pont de fin d'année")));
        assertThat(avecPont.joursDeLAnnee(2027)).last().extracting(JourFerieDto::statut, JourFerieDto::ponctuelId)
                .containsExactly(StatutJourFerie.AJOUTE, 7L);
        assertThat(avecPont.estFerie(LocalDate.of(2027, 12, 31))).isTrue();
        assertThat(calendrier().estFerie(LocalDate.of(2027, 12, 31))).isFalse();
    }

    @Test
    @DisplayName("Repères lisibles des fêtes : jour grégorien ou hégirien")
    void reperes() {
        assertThat(calendrier().fetes()).extracting(f -> f.repere()).containsExactly("30 juillet", "1er Chawwal");
    }

    @Test
    @DisplayName("Règle des jours ouvrés : les jours fériés sont sautés (exemple de la maquette, délai 3)")
    void dateSouhaiteeAvecJoursFeries() {
        LocalDate ouverture = LocalDate.of(2027, 3, 11);
        LocalDate aujourdhui = LocalDate.of(2027, 2, 1);
        // fériés estimés 09 et 10/03 : 08, 05, 04 → 04/03
        assertThat(DateSouhaiteeRegle.proposer(ouverture, 3, aujourdhui, calendrier())).isEqualTo(LocalDate.of(2027, 3, 4));
        // fériés confirmés 10 et 11/03 : 09, 08, 05 → 05/03
        assertThat(DateSouhaiteeRegle.proposer(ouverture, 3, aujourdhui, fitrConfirme())).isEqualTo(LocalDate.of(2027, 3, 5));
    }
}
