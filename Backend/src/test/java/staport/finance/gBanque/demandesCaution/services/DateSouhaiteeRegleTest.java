package staport.finance.gBanque.demandesCaution.services;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Règle de la date souhaitée (GBAN-80) : jours ouvrés hors samedis et dimanches, proposition et urgence. */
class DateSouhaiteeRegleTest {

    /** Jeudi 26/11/2026. */
    private static final LocalDate JEUDI = LocalDate.of(2026, 11, 26);

    @Test
    @DisplayName("Ouverture − N jours ouvrés : les samedis et dimanches ne comptent pas")
    void moinsJoursOuvres() {
        assertThat(DateSouhaiteeRegle.moinsJoursOuvres(LocalDate.of(2026, 12, 8), 3)).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(DateSouhaiteeRegle.moinsJoursOuvres(LocalDate.of(2026, 12, 14), 3)).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(DateSouhaiteeRegle.moinsJoursOuvres(LocalDate.of(2026, 12, 7), 1)).isEqualTo(LocalDate.of(2026, 12, 4));
        // ouverture un samedi : on compte depuis le vendredi précédent inclus
        assertThat(DateSouhaiteeRegle.moinsJoursOuvres(LocalDate.of(2026, 12, 12), 3)).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(DateSouhaiteeRegle.moinsJoursOuvres(LocalDate.of(2027, 1, 15), 3)).isEqualTo(LocalDate.of(2027, 1, 12));
    }

    @Test
    @DisplayName("Délai respectable : la date proposée est ouverture − N jours ouvrés, sans urgence")
    void propositionDansLesDelais() {
        LocalDate ouverture = LocalDate.of(2026, 12, 8);
        LocalDate proposee = DateSouhaiteeRegle.proposer(ouverture, 3, JEUDI);
        assertThat(proposee).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(DateSouhaiteeRegle.estUrgente(ouverture, proposee, 3)).isFalse();
        // limite : ouverture − N tombe aujourd'hui, ce n'est pas encore urgent
        LocalDate ouvertureLimite = LocalDate.of(2026, 12, 1);
        assertThat(DateSouhaiteeRegle.proposer(ouvertureLimite, 3, JEUDI)).isEqualTo(JEUDI);
        assertThat(DateSouhaiteeRegle.estUrgente(ouvertureLimite, JEUDI, 3)).isFalse();
    }

    @Test
    @DisplayName("Trop tard : prochain jour ouvré, au plus tard la veille ouvrée de l'ouverture, jamais avant aujourd'hui ; urgente")
    void propositionTropTard() {
        // ouverture lundi 30/11 : 3 jours ouvrés avant = mercredi 25/11, passé → vendredi 27/11
        LocalDate lundi = LocalDate.of(2026, 11, 30);
        LocalDate proposee = DateSouhaiteeRegle.proposer(lundi, 3, JEUDI);
        assertThat(proposee).isEqualTo(LocalDate.of(2026, 11, 27));
        assertThat(DateSouhaiteeRegle.estUrgente(lundi, proposee, 3)).isTrue();
        // ouverture demain : veille ouvrée = aujourd'hui
        assertThat(DateSouhaiteeRegle.proposer(LocalDate.of(2026, 11, 27), 3, JEUDI)).isEqualTo(JEUDI);
        // un samedi, ouverture le lundi : la veille ouvrée (vendredi) est passée → aujourd'hui
        LocalDate samedi = LocalDate.of(2026, 11, 28);
        assertThat(DateSouhaiteeRegle.proposer(lundi, 3, samedi)).isEqualTo(samedi);
        // ouverture lointaine mais délai long : prochain jour ouvré
        assertThat(DateSouhaiteeRegle.proposer(LocalDate.of(2026, 12, 4), 10, JEUDI)).isEqualTo(LocalDate.of(2026, 11, 27));
    }

    @Test
    @DisplayName("Urgence déduite des dates : date souhaitée postérieure à ouverture − N jours ouvrés")
    void urgence() {
        LocalDate ouverture = LocalDate.of(2026, 12, 8);
        assertThat(DateSouhaiteeRegle.estUrgente(ouverture, LocalDate.of(2026, 12, 2), 3)).isFalse();
        assertThat(DateSouhaiteeRegle.estUrgente(ouverture, LocalDate.of(2026, 12, 4), 3)).isTrue();
        assertThat(DateSouhaiteeRegle.estUrgente(null, LocalDate.of(2026, 12, 4), 3)).isFalse();
        assertThat(DateSouhaiteeRegle.estUrgente(ouverture, null, 3)).isFalse();
    }

    @Test
    @DisplayName("Jours ouvrés : du lundi au vendredi")
    void joursOuvres() {
        assertThat(DateSouhaiteeRegle.estOuvre(LocalDate.of(2026, 11, 27))).isTrue();
        assertThat(DateSouhaiteeRegle.estOuvre(LocalDate.of(2026, 11, 28))).isFalse();
        assertThat(DateSouhaiteeRegle.estOuvre(LocalDate.of(2026, 11, 29))).isFalse();
        assertThat(DateSouhaiteeRegle.plusJoursOuvres(LocalDate.of(2026, 11, 27), 1)).isEqualTo(LocalDate.of(2026, 11, 30));
    }
}
