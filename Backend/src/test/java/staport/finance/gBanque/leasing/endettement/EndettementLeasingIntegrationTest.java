package staport.finance.gBanque.leasing.endettement;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.SqlFixtures;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.leasing.endettement.controller.EndettementLeasingController;
import staport.finance.gBanque.leasing.endettement.dto.EndettementLeasingDTO;
import staport.finance.gBanque.leasing.endettement.dto.LigneEndettementDTO;
import staport.finance.gBanque.leasing.endettement.dto.PeriodeEndettementDTO;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-101 : endettement leasing sur la vraie base (agrégats, bornes d'année, cumul, exports, droits). La base est
 * partagée : les contrats du test sont annulés en fin de test, leurs années (2071 à 2073) ne servent à aucun autre, et le
 * cumul — qui porte sur tous les contrats antérieurs — se vérifie par différence.
 */
@Transactional
class EndettementLeasingIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong();
    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final String FINANCE = "DEPT_Finance:MEMBER";

    @Autowired private EndettementLeasingController controller;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private LigneEndettementDTO cumulInitial;

    @BeforeEach
    void preparer() {
        connecter(FINANCE);
        cumulInitial = calculer(2072, 2072).cumul();
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Prélèvement par date d'échéance (réglée ou non), investissement entier au mois de début du contrat")
    void prelevementEtInvestissementParMois() {
        long contrat = contrat("2072-02-29");
        echeance(contrat, "2072-02-29", "300.00", "PAYE");
        echeance(contrat, "2072-03-31", "100.25", "PREVU");
        echeance(contrat, "2073-01-01", "99.75", "PREVU");
        long autre = contrat("2072-03-01");
        echeance(autre, "2072-03-15", "50.00", "PREVU");

        EndettementLeasingDTO tableau = calculer(2072, 2072);

        verifier(tableau.mois().get(0), "0", "0");
        verifier(tableau.mois().get(1), "300.00", "500.00");
        verifier(tableau.mois().get(2), "150.25", "50.00");
        verifier(tableau.mois().get(11), "0", "0");
        verifier(tableau.total(), "450.25", "550.00");
        assertThat(tableau.mois().get(11).endettement())
                .isEqualByComparingTo(tableau.cumul().endettement().add(new BigDecimal("99.75")));
    }

    @Test
    @DisplayName("Bornes d'année : le 31/12 appartient à l'année précédente, le 01/01 au premier mois affiché")
    void bornesDAnnee() {
        long avant = contrat("2071-12-31");
        echeance(avant, "2071-12-31", "10.00", "PAYE");
        echeance(avant, "2072-01-01", "20.00", "PREVU");
        long apres = contrat("2072-01-01");
        echeance(apres, "2072-12-31", "40.00", "PREVU");
        echeance(apres, "2073-01-01", "80.00", "PREVU");

        EndettementLeasingDTO tableau = calculer(2072, 2072);

        verifierCumul(tableau.cumul(), "10.00", "30.00");
        verifier(tableau.mois().get(0), "20.00", "120.00");
        verifier(tableau.mois().get(11), "40.00", "0");
    }

    @Test
    @DisplayName("Cumul : seules les échéances réglées et échues des contrats commencés sont déduites")
    void cumulDesEcheancesReglees() {
        long contrat = contrat("2071-06-01");
        echeance(contrat, "2071-06-01", "100.00", "PAYE");
        echeance(contrat, "2071-07-01", "200.00", "PREVU");
        echeance(contrat, "2072-01-15", "400.00", "PAYE");
        long futur = contrat("2072-05-01");
        echeance(futur, "2071-12-01", "800.00", "PAYE");

        verifierCumul(calculer(2072, 2072).cumul(), "100.00", "700.00");
    }

    @Test
    @DisplayName("Cumul : une avance rattachée à un chèque est déduite dès que le chèque est réglé")
    void cumulDeLAvanceRattachee() {
        long contrat = contrat("2071-06-01");
        long banque = SqlFixtures.insererLigne(jdbc, "banque", Map.of("nom", "BANQUE ENDETTEMENT", "devise", "MAD"));
        long cheque = SqlFixtures.insererLigne(jdbc, "cheques",
                Map.of("statut", "ENCOURS", "type", "DECAISSEMENT", "banque_id", banque));
        SqlFixtures.insererLigne(jdbc, "echeance_leasing", Map.of("contrat_leasing_id", contrat, "date_echeance", "2071-06-01",
                "montant_ttc", new BigDecimal("150.00"), "statut_paiement", "PREVU",
                "moyen_paiement_type", "CHEQUE", "moyen_paiement_id", cheque));
        verifierCumul(calculer(2072, 2072).cumul(), "0", "150.00");

        jdbc.update("UPDATE cheques SET statut = 'REGLE' WHERE id = ?", cheque);

        verifierCumul(calculer(2072, 2072).cumul(), "150.00", "150.00");
    }

    @Test
    @DisplayName("Plage de deux années : 24 mois enchaînés et un seul total")
    void plageDeDeuxAnnees() {
        long contrat = contrat("2072-12-01");
        echeance(contrat, "2072-12-01", "60.00", "PREVU");
        echeance(contrat, "2073-01-01", "40.00", "PREVU");

        EndettementLeasingDTO tableau = calculer(2072, 2073);

        assertThat(tableau.mois()).hasSize(24);
        assertThat(tableau.mois().get(11).endettement())
                .isEqualByComparingTo(tableau.cumul().endettement().add(new BigDecimal("40.00")));
        assertThat(tableau.mois().get(12).endettement()).isEqualByComparingTo(tableau.cumul().endettement());
        assertThat(tableau.total().libelle()).isEqualTo("Total 2072 à 2073");
        verifier(tableau.total(), "100.00", "100.00");
    }

    @Test
    @DisplayName("Excel : cumul, douze mois, total dont l'endettement reste vide ; montants numériques")
    void exportExcel() throws Exception {
        long contrat = contrat("2072-01-10");
        echeance(contrat, "2072-01-10", "1234.56", "PREVU");

        byte[] excel = controller.exporterExcel(new PeriodeEndettementDTO(2072, 2072), null).getBody();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo("Endettement leasing");
            assertThat(textes(sheet.getRow(3))).containsExactly("Mois", "Prélèvement mensuel leasing (DH)",
                    "Investissement leasing (DH)", "Endettement leasing (DH)");
            assertThat(sheet.getRow(4).getCell(0).getStringCellValue()).isEqualTo("Cumul 2071");
            assertThat(sheet.getRow(5).getCell(0).getStringCellValue()).isEqualTo("Janvier 2072");
            assertThat(sheet.getRow(5).getCell(1).getNumericCellValue()).isEqualTo(1234.56);
            XSSFRow total = sheet.getRow(17);
            assertThat(total.getCell(0).getStringCellValue()).isEqualTo("Total 2072");
            assertThat(total.getCell(2).getNumericCellValue()).isEqualTo(1234.56);
            assertThat(total.getCell(3).getCellType()).isEqualTo(CellType.BLANK);
            assertThat(sheet.getLastRowNum()).isEqualTo(17);
        }
    }

    @Test
    @DisplayName("PDF : une année tient sur une page, avec le cumul, les mois et le total ; colonnes choisies respectées")
    void exportPdf() throws Exception {
        long contrat = contrat("2072-01-10");
        echeance(contrat, "2072-01-10", "1234.56", "PREVU");

        byte[] pdf = controller.exporterPdf(new PeriodeEndettementDTO(2072, 2072), List.of("prelevement")).getBody();

        try (PdfReader lecteur = new PdfReader(pdf)) {
            assertThat(lecteur.getNumberOfPages()).isEqualTo(1);
            assertThat(new PdfTextExtractor(lecteur).getTextFromPage(1)).contains("Endettement leasing", "Période : 2072",
                    "Cumul 2071", "Janvier 2072", "Décembre 2072", "Total 2072", "1 234,56")
                    .doesNotContain("Investissement leasing (DH)");
        }
    }

    @Test
    @DisplayName("Finance et l'administrateur accèdent au tableau et aux exports, un autre département non")
    void droits() {
        PeriodeEndettementDTO periode = new PeriodeEndettementDTO(2072, 2072);
        for (String autorisee : List.of(FINANCE, "DEPT_Finance:DIRECTOR", "SYSTEM_ADMIN")) {
            connecter(autorisee);
            assertThat(controller.calculer(periode).getStatusCode().value()).isEqualTo(200);
            assertThat(controller.exporterPdf(periode, null).getStatusCode().value()).isEqualTo(200);
            assertThat(controller.exporterExcel(periode, null).getStatusCode().value()).isEqualTo(200);
        }
        connecter("DEPT_MARCHES:MEMBER");
        assertThatThrownBy(() -> controller.calculer(periode)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.exporterPdf(periode, null)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.exporterExcel(periode, null)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("HTTP : réponse et fichiers nommés, période invalide refusée en 400 avec un message clair")
    void http() throws Exception {
        Cookie admin = admin();
        assertThat(mockMvc.perform(get("/endettement-leasing").param("anneeDebut", "2072").param("anneeFin", "2072"))
                .andReturn().getResponse().getStatus()).isIn(401, 403);
        mockMvc.perform(get("/endettement-leasing").cookie(admin).param("anneeDebut", "2072").param("anneeFin", "2072"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cumul.libelle").value("Cumul 2071"))
                .andExpect(jsonPath("$.mois.length()").value(12))
                .andExpect(jsonPath("$.total.endettement").isEmpty());
        mockMvc.perform(get("/endettement-leasing/export/excel").cookie(admin).param("anneeDebut", "2072").param("anneeFin", "2072"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("endettement_leasing_")));

        mockMvc.perform(get("/endettement-leasing").cookie(admin).param("anneeDebut", "2073").param("anneeFin", "2072"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("L'année de fin doit être supérieure ou égale à l'année de début."));
        mockMvc.perform(get("/endettement-leasing").cookie(admin).param("anneeDebut", "1999").param("anneeFin", "2072"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("L'année de début doit être comprise entre 2000 et 2100"));
        mockMvc.perform(get("/endettement-leasing").cookie(admin).param("anneeDebut", "2072"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("L'année de fin est obligatoire"));
    }

    private EndettementLeasingDTO calculer(int debut, int fin) {
        return controller.calculer(new PeriodeEndettementDTO(debut, fin)).getBody();
    }

    private long contrat(String dateDebut) {
        return SqlFixtures.insererLigne(jdbc, "contrat_leasing",
                Map.of("date_debut", dateDebut, "numero_contrat", "ENDETTEMENT-" + UNICITE.incrementAndGet()));
    }

    private void echeance(long contrat, String date, String montant, String statut) {
        SqlFixtures.insererLigne(jdbc, "echeance_leasing", Map.of("contrat_leasing_id", contrat, "date_echeance", date,
                "montant_ttc", new BigDecimal(montant), "statut_paiement", statut));
    }

    private static void verifier(LigneEndettementDTO ligne, String prelevement, String investissement) {
        assertThat(ligne.prelevement()).as(ligne.libelle()).isEqualByComparingTo(prelevement);
        assertThat(ligne.investissement()).as(ligne.libelle()).isEqualByComparingTo(investissement);
    }

    /** Part du cumul due aux contrats du test : la base partagée peut contenir d'autres contrats antérieurs. */
    private void verifierCumul(LigneEndettementDTO cumul, String prelevement, String investissement) {
        assertThat(cumul.prelevement().subtract(cumulInitial.prelevement())).isEqualByComparingTo(prelevement);
        assertThat(cumul.investissement().subtract(cumulInitial.investissement())).isEqualByComparingTo(investissement);
        assertThat(cumul.endettement()).isEqualByComparingTo(cumul.investissement().subtract(cumul.prelevement()));
    }

    private static List<String> textes(XSSFRow row) {
        return IntStream.range(0, row.getLastCellNum()).mapToObj(i -> row.getCell(i).getStringCellValue()).toList();
    }

    private Cookie admin() throws Exception {
        String username = "it-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        return mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
    }

    private static void connecter(String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "testeur", null, Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList()));
    }
}
