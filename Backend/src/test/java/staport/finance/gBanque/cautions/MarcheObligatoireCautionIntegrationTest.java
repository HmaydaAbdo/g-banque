package staport.finance.gBanque.cautions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.cautions.dtos.request.CautionCreateDto;
import staport.finance.gBanque.cautions.dtos.request.CautionUpdateDto;
import staport.finance.gBanque.cautions.dtos.request.CloturerCautionRequest;
import staport.finance.gBanque.cautions.dtos.response.CautionResponseDto;
import staport.finance.gBanque.cautions.exceptions.CautionBusinessException;
import staport.finance.gBanque.cautions.services.ICautionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Règle métier : une caution est rattachée à un marché, sauf la caution provisoire (code {@code CAUT_PROV}).
 * Elle s'applique à la création, à la modification et à la clôture.
 */
class MarcheObligatoireCautionIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong(900_000);

    @Autowired private ICautionService cautions;
    @Autowired private JdbcTemplate jdbc;

    private long banque() {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'MO" + n + "', 'Agence', 'BANQUE MO" + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    /** Nature identifiée par son code (la provisoire existe peut-être déjà : on la réutilise). */
    private long nature(String code) {
        return jdbc.queryForObject("INSERT INTO nature_ligne_fonctionnelle (date_creation, date_modification, code, portee, description, label) "
                + "VALUES (CURRENT_DATE, CURRENT_DATE, '" + code + "', 'GENERALE', 'Test', 'Libellé " + code + "') "
                + "ON CONFLICT (code) DO UPDATE SET description = EXCLUDED.description RETURNING id", Long.class);
    }

    private CautionCreateDto creation(long banque, long nature) {
        return new CautionCreateDto(banque, nature, null, LocalDate.now(), "MO-" + UNICITE.incrementAndGet(),
                "Désignation", "Organisme", new BigDecimal("100000.00"), new BigDecimal("1.5"), null);
    }

    @Test
    @DisplayName("Une caution provisoire peut être créée sans marché")
    void provisoireSansMarche() {
        long banque = banque();
        long provisoire = nature("CAUT_PROV");
        // Une ligne fonctionnelle active est nécessaire pour consommer un plafond.
        jdbc.update("INSERT INTO ligne_fonctionnelle (banque_id, nature_ligne_id, actif, date_depart, date_fin, taux, plafond, "
                + "date_creation, date_modification) VALUES (" + banque + ", " + provisoire + ", true, DATE '2026-01-01', "
                + "DATE '2030-12-31', 1.25, 1000000, now(), now())");

        CautionResponseDto creee = cautions.creer(creation(banque, provisoire));
        assertThat(creee.id()).isNotNull();
    }

    @Test
    @DisplayName("Toute autre nature exige un marché : création refusée sans marché")
    void autreNatureSansMarcheRefusee() {
        assertThatThrownBy(() -> cautions.creer(creation(banque(), nature("CAUT_DEF"))))
                .isInstanceOf(CautionBusinessException.class)
                .hasMessageContaining("marché est obligatoire");
    }

    @Test
    @DisplayName("Modification et clôture d'une caution non provisoire sans marché sont refusées ; rien n'est modifié en base")
    void ancienneCautionSansMarche() {
        long banque = banque();
        long nature = nature("CAUT_DEF");
        long id = jdbc.queryForObject("INSERT INTO cautions (created_at, updated_at, date_de_prise, montant, taux, banque_id, nature_id, "
                + "designation, numero_caution, organisme, actif) VALUES (CURRENT_DATE, CURRENT_DATE, CURRENT_DATE, 1000, 1, " + banque + ", "
                + nature + ", 'Ancienne', 'ANC" + UNICITE.incrementAndGet() + "', 'Organisme', true) RETURNING id", Long.class);

        CautionUpdateDto modif = new CautionUpdateDto(banque, nature, null, LocalDate.now(), null, "ANC-X", "Ancienne",
                "Organisme", new BigDecimal("1000.00"), BigDecimal.ONE, null);
        assertThatThrownBy(() -> cautions.modifier(id, modif)).isInstanceOf(CautionBusinessException.class);
        assertThatThrownBy(() -> cautions.cloturer(id, new CloturerCautionRequest(LocalDate.now())))
                .isInstanceOf(CautionBusinessException.class);

        assertThat(jdbc.queryForObject("SELECT actif FROM cautions WHERE id = " + id, Boolean.class)).isTrue();
    }
}
