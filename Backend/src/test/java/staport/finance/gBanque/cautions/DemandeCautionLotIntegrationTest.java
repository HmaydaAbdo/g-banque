package staport.finance.gBanque.cautions;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.cautions.dtos.request.CautionCreateDto;
import staport.finance.gBanque.cautions.dtos.response.CautionResponseDto;
import staport.finance.gBanque.cautions.exceptions.CautionBusinessException;
import staport.finance.gBanque.cautions.services.ICautionService;
import staport.finance.gBanque.demandesCaution.lot.ColonneImportDemande;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Import en lot des demandes de caution par HTTP (session administrateur réelle) : modèle Excel, analyse du
 * fichier (nettoyage, anomalies, doublons, fichiers invalides ou alourdis), contrôle du lot et création en une
 * seule transaction, plus le lien « numéro d'appel d'offres » porté par la caution.
 */
class DemandeCautionLotIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final AtomicLong UNICITE = new AtomicLong(800_000);
    private static final LocalDate ORIGINE_EXCEL = LocalDate.of(1899, 12, 30);

    @Autowired private staport.finance.gBanque.demandesCaution.services.DateSouhaiteeRegle dateSouhaiteeRegle;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ICautionService cautions;

    private Cookie access;
    private Cookie xsrf;

    @BeforeEach
    void connexion() throws Exception {
        creerSession(true);
    }

    private void creerSession(boolean admin) throws Exception {
        String username = "lot-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(admin);
        userRepository.save(user);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
        access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        xsrf = login.getResponse().getCookie("XSRF-TOKEN");
        assertThat(access).isNotNull();
    }

    // ── Construction de fichiers Excel ───────────────────────────────────────

    private static final String[] ENTETES = {"AO N°", "Objet", "Ville d'exécution", "Montant de la Caution",
            "Date d'ouverture", "Maître d'Ouvrage", "Budget"};

    private static long serie(LocalDate date) {
        return ChronoUnit.DAYS.between(ORIGINE_EXCEL, date);
    }

    /** Classeur d'une feuille ; chaque ligne est un tableau de String, Number ou null. */
    private byte[] classeur(String nomFeuille, List<Object[]> lignes) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Sheet feuille = wb.createSheet(nomFeuille);
            for (int i = 0; i < lignes.size(); i++) {
                Row row = feuille.createRow(i);
                Object[] valeurs = lignes.get(i);
                for (int j = 0; j < valeurs.length; j++) {
                    if (valeurs[j] instanceof Number n) row.createCell(j).setCellValue(n.doubleValue());
                    else if (valeurs[j] != null) row.createCell(j).setCellValue(valeurs[j].toString());
                }
            }
            wb.write(sortie);
            return sortie.toByteArray();
        }
    }

    /** Les paramètres gardent l'ordre de lecture habituel des tests ; la ligne produite suit l'ordre du fichier de Finance. */
    private Object[] ligne(Object numero, Object objet, Object budget, Object ville, Object ouverture, Object maitre, Object montant) {
        return new Object[]{numero, objet, ville, montant, ouverture, maitre, budget};
    }

    private ResultActions analyser(String nom, byte[] contenu) throws Exception {
        return mockMvc.perform(multipart("/demandes-caution/lot/analyse")
                .file(new MockMultipartFile("fichier", nom, XLSX, contenu)).cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()));
    }

    private String ref(String prefixe) {
        return prefixe + UNICITE.incrementAndGet();
    }

    // ── Modèle ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Le modèle téléchargé porte les colonnes de l'application dans l'ordre de lecture, une ligne d'exemple et un mode d'emploi")
    void modeleTelechargeable() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/demandes-caution/lot/modele").cookie(access))
                .andExpect(status().isOk()).andExpect(content().contentType(XLSX)).andReturn();
        assertThat(resultat.getResponse().getHeader("Content-Disposition")).contains("modele-import-demandes-caution.xlsx");
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(resultat.getResponse().getContentAsByteArray()))) {
            Sheet demandes = wb.getSheet("Demandes");
            for (ColonneImportDemande colonne : ColonneImportDemande.values()) {
                assertThat(demandes.getRow(0).getCell(colonne.ordinal()).getStringCellValue()).isEqualTo(colonne.libelle());
            }
            assertThat(demandes.getRow(1).getCell(0).getStringCellValue()).startsWith("EXEMPLE");
            assertThat(wb.getSheet("Mode d'emploi")).isNotNull();
        }
    }

    @Test
    @DisplayName("Le modèle téléchargé, rempli sans retirer l'exemple, est relu : l'exemple est ignoré")
    void modeleRelu() throws Exception {
        byte[] modele = mockMvc.perform(get("/demandes-caution/lot/modele").cookie(access)).andReturn().getResponse().getContentAsByteArray();
        byte[] rempli;
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(modele)); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Row row = wb.getSheet("Demandes").createRow(2);
            row.createCell(0).setCellValue(ref("MOD-"));
            row.createCell(1).setCellValue("Travaux de test");
            row.createCell(2).setCellValue("Rabat");
            row.createCell(3).setCellValue(50000);
            row.createCell(4).setCellValue(serie(LocalDate.now().plusDays(20)));
            row.createCell(5).setCellValue("DPETL");
            row.createCell(6).setCellValue(1000000);
            wb.write(sortie);
            rempli = sortie.toByteArray();
        }
        analyser("modele.xlsx", rempli).andExpect(status().isOk())
                .andExpect(jsonPath("$.lignesExemplesIgnorees").value(1))
                .andExpect(jsonPath("$.lignes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].villeExecution").value("Rabat"))
                .andExpect(jsonPath("$.lignes[0].anomalies.length()").value(0));
    }

    // ── Analyse ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Analyse par position : intitulés libres, ligne de titre, dates en série ou en texte, espaces, villes et arrondis")
    void analyseNettoieEtSignale() throws Exception {
        LocalDate ouverture = LocalDate.now().plusDays(10);
        List<Object[]> lignes = new ArrayList<>();
        lignes.add(new Object[]{"LISTE DES AO"});
        lignes.add(new Object[]{});
        lignes.add(new Object[]{"Réf.", "Intitulé libre", "Lieu", "Combien", "Quand", "Pour qui", "Enveloppe"});
        lignes.add(ligne(" 62/2026 ", "  travaux   d'élargissement ", 44512054.799999997, "el kelaa  sraghna", serie(ouverture), "DPETL", 800000));
        lignes.add(ligne("63/2026", "Objet B", "1 234 567,50 MAD", "Rabat",
                LocalDate.now().plusDays(1).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")), "DPETL", "800 000"));
        lignes.add(ligne("", "Objet C", "abc", "Rabat", "pas une date", "DPETL", -5));
        analyser("ao.xlsx", classeur("Feuil1", lignes)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes.length()").value(3))
                // GBAN-74 : le délai en vigueur accompagne l'analyse (notes « ouverture − N jours ouvrés »)
                .andExpect(jsonPath("$.delaiJoursOuvres").value(dateSouhaiteeRegle.delaiJoursOuvres()))
                // ligne A : tout est propre ; la date souhaitée est proposée selon la règle des jours ouvrés (GBAN-80)
                .andExpect(jsonPath("$.lignes[0].ligne").value(4))
                .andExpect(jsonPath("$.lignes[0].numeroAppelOffres").value("62/2026"))
                .andExpect(jsonPath("$.lignes[0].objet").value("travaux d'élargissement"))
                .andExpect(jsonPath("$.lignes[0].budget").value(44512054.80))
                .andExpect(jsonPath("$.lignes[0].villeExecution").value("El Kelaa Sraghna"))
                .andExpect(jsonPath("$.lignes[0].dateOuverture").value(ouverture.toString()))
                .andExpect(jsonPath("$.lignes[0].dateSouhaitee").value(dateSouhaiteeRegle.proposer(ouverture).dateSouhaitee().toString()))
                .andExpect(jsonPath("$.lignes[0].corrections[?(@ =~ /Date souhaitée proposée.*/)]").exists())
                .andExpect(jsonPath("$.lignes[0].anomalies.length()").value(0))
                // ligne B : montants en texte relus ; ouverture demain : date proposée, demande urgente (avertissement)
                .andExpect(jsonPath("$.lignes[1].budget").value(1234567.50))
                .andExpect(jsonPath("$.lignes[1].montantDemande").value(800000.00))
                .andExpect(jsonPath("$.lignes[1].dateSouhaitee").value(
                        dateSouhaiteeRegle.proposer(LocalDate.now().plusDays(1)).dateSouhaitee().toString()))
                .andExpect(jsonPath("$.lignes[1].anomalies[?(@.champ=='dateSouhaitee' && @.bloquante==false)]").exists())
                // ligne C : numéro absent, budget, date et montant invalides
                .andExpect(jsonPath("$.lignes[2].anomalies[?(@.champ=='numeroAppelOffres')]").exists())
                .andExpect(jsonPath("$.lignes[2].anomalies[?(@.champ=='budget')]").exists())
                .andExpect(jsonPath("$.lignes[2].anomalies[?(@.champ=='dateOuverture')]").exists())
                .andExpect(jsonPath("$.lignes[2].anomalies[?(@.champ=='montantDemande')]").exists());
    }

    @Test
    @DisplayName("Analyse : saisie trop longue, montant supérieur au budget, date d'ouverture passée et date souhaitée fournie")
    void analyseAvertissements() throws Exception {
        List<Object[]> lignes = new ArrayList<>();
        lignes.add(new Object[]{"AO N°", "Objet", "Ville d'exécution", "Montant de la Caution",
                "Date d'ouverture", "Maître d'Ouvrage", "Budget", "Date souhaitée de réception"});
        lignes.add(new Object[]{"AO 1", "O".repeat(256), "Rabat", 5000, serie(LocalDate.now().minusDays(3)), "DPETL", 1000,
                serie(LocalDate.now().plusDays(1))});
        analyser("ao.xlsx", classeur("Feuil1", lignes)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].anomalies[?(@.champ=='objet' && @.bloquante==true)]").exists())
                .andExpect(jsonPath("$.lignes[0].anomalies[?(@.champ=='montantDemande' && @.bloquante==false)]").exists())
                .andExpect(jsonPath("$.lignes[0].anomalies[?(@.champ=='dateOuverture' && @.bloquante==false)]").exists())
                // date souhaitée après l'ouverture : bloquante (GBAN-80)
                .andExpect(jsonPath("$.lignes[0].anomalies[?(@.champ=='dateSouhaitee' && @.bloquante==true)]").exists())
                .andExpect(jsonPath("$.lignes[0].dateSouhaitee").value(LocalDate.now().plusDays(1).toString()));
    }

    @Test
    @DisplayName("Doublons : demandes et cautions déjà liées au même N° d'appel d'offres, et lignes répétées dans le fichier")
    void doublons() throws Exception {
        String numero = ref("DUP-");
        Map<String, Object> existante = demande(numero, "PROVISOIRE", null);
        mockMvc.perform(demandeRequete("/demandes-caution", existante)).andExpect(status().isCreated());
        long banque = banque();
        ligneActive(banque, nature("CAUT_PROV"));
        cautions.creer(new CautionCreateDto(banque, nature("CAUT_PROV"), null, LocalDate.now(), ref("CAU-"), "Désignation", "Organisme",
                new BigDecimal("100000.00"), new BigDecimal("1.5"), numero.toLowerCase()));

        List<Object[]> lignes = new ArrayList<>();
        lignes.add(ENTETES);
        lignes.add(ligne(numero, "Objet", 1000, "Rabat", serie(LocalDate.now().plusDays(10)), "DPETL", 500));
        lignes.add(ligne(numero, "Objet bis", 1000, "Rabat", serie(LocalDate.now().plusDays(10)), "DPETL", 500));
        lignes.add(ligne(ref("NEUF-"), "Objet neuf", 1000, "Rabat", serie(LocalDate.now().plusDays(10)), "DPETL", 500));
        analyser("ao.xlsx", classeur("Feuil1", lignes)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].doublon.demandes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].doublon.demandes[0].statut").value("A_VALIDER_DT"))
                .andExpect(jsonPath("$.lignes[0].doublon.cautions.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].doublon.autresLignes[0]").value(3))
                .andExpect(jsonPath("$.lignes[1].doublon.autresLignes[0]").value(2))
                .andExpect(jsonPath("$.lignes[2].doublon").doesNotExist());
    }

    @Test
    @DisplayName("Fichier alourdi par des lignes vides mises en forme : seules les lignes de données sont lues")
    void fichierAlourdi() throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Sheet feuille = wb.createSheet("Feuil1");
            CellStyle style = wb.createCellStyle();
            style.setWrapText(true);
            Row entete = feuille.createRow(0);
            for (int j = 0; j < ENTETES.length; j++) entete.createCell(j).setCellValue(ENTETES[j]);
            Row donnees = feuille.createRow(1);
            Object[] valeurs = ligne(ref("LRD-"), "Objet", 1000, "Rabat", serie(LocalDate.now().plusDays(10)), "DPETL", 500);
            for (int j = 0; j < valeurs.length; j++) {
                if (valeurs[j] instanceof Number n) donnees.createCell(j).setCellValue(n.doubleValue());
                else donnees.createCell(j).setCellValue(valeurs[j].toString());
            }
            for (int i = 2; i < 3_000; i++) {
                Row vide = feuille.createRow(i);
                for (int j = 0; j < 10; j++) vide.createCell(j).setCellStyle(style);
            }
            wb.write(sortie);
            analyser("lourd.xlsx", sortie.toByteArray()).andExpect(status().isOk()).andExpect(jsonPath("$.lignes.length()").value(1));
        }
    }

    @Test
    @DisplayName("Fichiers refusés avec un message clair : nombre de colonnes (7 ou 8), colonne vide, donnée en trop, format, aucun en-tête, exemple seul, trop de lignes, vide")
    void fichiersRefuses() throws Exception {
        List<Object[]> sixColonnes = new ArrayList<>();
        sixColonnes.add(new Object[]{"a", "b", "c", "d", "e", "f"});
        sixColonnes.add(new Object[]{"A", "B", "Rabat", 100, 46400, "DPETL"});
        analyser("ao.xlsx", classeur("Feuil1", sixColonnes)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("exactement 7 colonnes")))
                .andExpect(jsonPath("$.message").value(containsString("Colonnes trouvées : 6")))
                .andExpect(jsonPath("$.message").value(containsString("modèle")));

        List<Object[]> neufColonnes = new ArrayList<>();
        neufColonnes.add(new Object[]{"a", "b", "c", "d", "e", "f", "g", "h", "Commentaire"});
        neufColonnes.add(new Object[]{"A", "B", "Rabat", 100, 46400, "DPETL", 1000, null, "remarque"});
        analyser("ao.xlsx", classeur("Feuil1", neufColonnes)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Colonnes trouvées : 9")));

        List<Object[]> colonneVide = new ArrayList<>();
        colonneVide.add(new Object[]{"a", "b", "c", null, "d", "e", "f", "g"});
        colonneVide.add(new Object[]{"A", "B", "Rabat", null, 100, 46400, "DPETL", 1000});
        analyser("ao.xlsx", classeur("Feuil1", colonneVide)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("sans colonne vide")));

        List<Object[]> donneeEnTrop = new ArrayList<>();
        donneeEnTrop.add(ENTETES);
        donneeEnTrop.add(new Object[]{"A", "B", "Rabat", 100, serie(LocalDate.now().plusDays(10)), "DPETL", 1000, null, "remarque cachée"});
        analyser("ao.xlsx", classeur("Feuil1", donneeEnTrop)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("colonne I")));

        List<Object[]> huitColonnes = new ArrayList<>();
        huitColonnes.add(new Object[]{"a", "b", "c", "d", "e", "f", "g", "h"});
        huitColonnes.add(new Object[]{"A", "B", "Rabat", 100, serie(LocalDate.now().plusDays(10)), "DPETL", 1000, serie(LocalDate.now().plusDays(8))});
        analyser("ao.xlsx", classeur("Feuil1", huitColonnes)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].dateSouhaitee").value(LocalDate.now().plusDays(8).toString()));

        List<Object[]> typesInverses = new ArrayList<>();
        typesInverses.add(ENTETES);
        typesInverses.add(new Object[]{"A", "B", 1000, "Rabat", "DPETL", 100, serie(LocalDate.now().plusDays(10))});
        analyser("ao.xlsx", classeur("Feuil1", typesInverses)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].anomalies.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        analyser("ao.csv", "a;b".getBytes()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString(".xlsx")));
        analyser("ao.xlsx", "ce n'est pas un classeur".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Excel")));
        analyser("ao.xlsx", classeur("Feuil1", List.<Object[]>of(new Object[]{"rien"}))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Aucun en-tête")));

        List<Object[]> exempleSeul = new ArrayList<>();
        exempleSeul.add(ENTETES);
        exempleSeul.add(ligne("EXEMPLE — à supprimer", "Objet", 1000, "Rabat", 46400, "DPETL", 100));
        analyser("ao.xlsx", classeur("Feuil1", exempleSeul)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("exemple")));

        List<Object[]> trop = new ArrayList<>();
        trop.add(ENTETES);
        for (int i = 0; i < 501; i++) trop.add(ligne("N" + i, "Objet", 1000, "Rabat", serie(LocalDate.now().plusDays(10)), "DPETL", 100));
        analyser("ao.xlsx", classeur("Feuil1", trop)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("500")));

        mockMvc.perform(multipart("/demandes-caution/lot/analyse").file(new MockMultipartFile("fichier", "vide.xlsx", XLSX, new byte[0]))
                .cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())).andExpect(status().isBadRequest());
    }

    // ── Contrôle et création du lot ──────────────────────────────────────────

    private Map<String, Object> demande(String reference, String type, Long marcheId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("referenceContexte", reference);
        m.put("nomMarche", "Objet " + reference);
        m.put("montantMarche", 1000000);
        m.put("typeCaution", type);
        m.put("montantCaution", 50000);
        m.put("maitreOuvrage", "DPETL");
        m.put("dateSouhaitee", LocalDate.now().plusDays(5).toString());
        m.put("villeExecution", "Rabat");
        m.put("dateOuverture", "PROVISOIRE".equals(type) ? LocalDate.now().plusDays(7).toString() : null);
        m.put("marcheId", marcheId);
        m.put("modeleCaution", "STANDARD");
        m.put("modeDepot", "PHYSIQUE");
        return m;
    }

    private MockMultipartHttpServletRequestBuilder demandeRequete(String url, Map<String, Object> demande) throws Exception {
        return (MockMultipartHttpServletRequestBuilder) multipart(url)
                .file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(demande)))
                .cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    private ResultActions creerLot(List<Map<String, Object>> demandes, MockMultipartFile... exemples) throws Exception {
        MockMultipartHttpServletRequestBuilder requete = (MockMultipartHttpServletRequestBuilder) multipart("/demandes-caution/lot")
                .file(new MockMultipartFile("demandes", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(demandes)))
                .cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
        for (MockMultipartFile exemple : exemples) requete.file(exemple);
        return mockMvc.perform(requete);
    }

    private int compter(String prefixe) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM demande_caution WHERE reference_contexte LIKE ?", Integer.class, prefixe + "%");
    }

    @Test
    @DisplayName("Création en lot : une seule ligne invalide et aucune demande n'est créée, l'erreur désigne la ligne")
    void toutOuRien() throws Exception {
        String prefixe = ref("TOR-") + "-";
        Map<String, Object> invalide = demande(prefixe + "2", "PROVISOIRE", null);
        invalide.put("montantCaution", -1);
        creerLot(List.of(demande(prefixe + "1", "PROVISOIRE", null), invalide, demande(prefixe + "3", "PROVISOIRE", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Aucune demande n'a été créée")))
                .andExpect(jsonPath("$.message").value(containsString("Ligne 2")));
        assertThat(compter(prefixe)).isZero();
    }

    @Test
    @DisplayName("Création en lot : toutes les demandes sont créées au statut À signer DT, avec l'exemple de la ligne au modèle spécifique")
    void creationReussie() throws Exception {
        String prefixe = ref("OK-") + "-";
        Map<String, Object> specifique = demande(prefixe + "2", "PROVISOIRE", null);
        specifique.put("modeleCaution", "SPECIFIQUE");
        MockMultipartFile exemple = new MockMultipartFile("exemple_1", "exemple.pdf", "application/pdf", "contenu".getBytes());
        creerLot(List.of(demande(prefixe + "1", "PROVISOIRE", null), specifique, demande(prefixe + "3", "PROVISOIRE", null)), exemple)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[1].exempleNomFichier").value("exemple.pdf"))
                .andExpect(jsonPath("$[0].statut").value("A_VALIDER_DT"));
        assertThat(compter(prefixe)).isEqualTo(3);
    }

    @Test
    @DisplayName("Création en lot : un modèle spécifique sans exemple refuse tout le lot ; un lot vide ou trop grand est refusé")
    void creationRefusee() throws Exception {
        String prefixe = ref("KO-") + "-";
        Map<String, Object> specifique = demande(prefixe + "2", "PROVISOIRE", null);
        specifique.put("modeleCaution", "SPECIFIQUE");
        creerLot(List.of(demande(prefixe + "1", "PROVISOIRE", null), specifique)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Joignez l'exemple")));
        assertThat(compter(prefixe)).isZero();

        creerLot(List.of()).andExpect(status().isBadRequest());
        List<Map<String, Object>> trop = new ArrayList<>();
        for (int i = 0; i < 501; i++) trop.add(demande(prefixe + i, "PROVISOIRE", null));
        creerLot(trop).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString("500")));
        assertThat(compter(prefixe)).isZero();
    }

    @Test
    @DisplayName("Contrôle : erreurs par ligne (nature autre que provisoire, exemple manquant, mode de dépôt absent) et doublon dans le lot, sans rien enregistrer")
    void controle() throws Exception {
        String prefixe = ref("CTL-") + "-";
        Map<String, Object> specifique = demande(prefixe + "1", "PROVISOIRE", null);
        specifique.put("modeleCaution", "SPECIFIQUE");
        Map<String, Object> sansModeDepot = demande(prefixe + "4", "PROVISOIRE", null);
        sansModeDepot.put("modeDepot", null);
        List<Map<String, Object>> lignes = List.of(
                Map.of("demande", demande(prefixe + "0", "PROVISOIRE", null), "exempleJoint", false),
                Map.of("demande", demande(prefixe + "0", "DEFINITIVE", null), "exempleJoint", false),
                Map.of("demande", specifique, "exempleJoint", false),
                Map.of("demande", demande(prefixe + "3", "PROVISOIRE", marche()), "exempleJoint", false),
                Map.of("demande", sansModeDepot, "exempleJoint", false));
        mockMvc.perform(post("/demandes-caution/lot/controle").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(lignes)).cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].erreurs.length()").value(0))
                .andExpect(jsonPath("$[0].doublon.autresLignes[0]").value(2))
                .andExpect(jsonPath("$[1].erreurs[0]").value(containsString("ne crée que des demandes de caution provisoire")))
                .andExpect(jsonPath("$[2].erreurs[0]").value(containsString("Joignez l'exemple")))
                .andExpect(jsonPath("$[3].erreurs[0]").value(containsString("Aucun marché")))
                .andExpect(jsonPath("$[4].erreurs[0]").value(containsString("mode de dépôt")));
        assertThat(compter(prefixe)).isZero();
    }

    @Test
    @DisplayName("GBAN-74 : l'import ne crée que des cautions provisoires ; une autre nature, même rattachée à un marché, refuse tout le lot")
    void provisoiresSeulement() throws Exception {
        String prefixe = ref("PRV-") + "-";
        Map<String, Object> definitive = demande(prefixe + "2", "DEFINITIVE", marche());
        mockMvc.perform(post("/demandes-caution/lot/controle").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(List.of(Map.of("demande", definitive, "exempleJoint", false))))
                        .cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].erreurs.length()").value(1))
                .andExpect(jsonPath("$[0].erreurs[0]").value("L'import Excel ne crée que des demandes de caution provisoire."));
        creerLot(List.of(demande(prefixe + "1", "PROVISOIRE", null), definitive))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("ne crée que des demandes de caution provisoire")));
        assertThat(compter(prefixe)).isZero();
    }

    @Test
    @DisplayName("Droits : un utilisateur sans département Marchés ni Finance n'a accès à aucun point de l'import")
    void droits() throws Exception {
        creerSession(false);
        mockMvc.perform(get("/demandes-caution/lot/modele").cookie(access)).andExpect(status().isForbidden());
        analyser("ao.xlsx", new byte[]{1}).andExpect(status().isForbidden());
        mockMvc.perform(post("/demandes-caution/lot/controle").contentType(MediaType.APPLICATION_JSON).content("[]")
                .cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())).andExpect(status().isForbidden());
        creerLot(List.of(demande(ref("DRT-"), "PROVISOIRE", null))).andExpect(status().isForbidden());
    }

    // ── Numéro d'appel d'offres sur la caution ───────────────────────────────

    @Test
    @DisplayName("Caution : le numéro d'appel d'offres n'est accepté que pour la caution provisoire")
    void numeroAppelOffresCaution() {
        long banque = banque();
        String numero = ref("AOC-");
        ligneActive(banque, nature("CAUT_PROV"));
        CautionResponseDto creee = cautions.creer(new CautionCreateDto(banque, nature("CAUT_PROV"), null, LocalDate.now(), ref("CAU-"),
                "Désignation", "Organisme", new BigDecimal("100000.00"), new BigDecimal("1.5"), numero));
        assertThat(creee.numeroAppelOffres()).isEqualTo(numero);
        assertThat(cautions.rechercherParNumeroAppelOffres(" " + numero.toLowerCase() + " ")).extracting(CautionResponseDto::id)
                .containsExactly(creee.id());
        assertThat(cautions.rechercherParNumeroAppelOffres("INCONNU-X")).isEmpty();

        assertThatThrownBy(() -> cautions.creer(new CautionCreateDto(banque, nature("CAUT_DEF"), marche(), LocalDate.now(), ref("CAU-"),
                "Désignation", "Organisme", new BigDecimal("100000.00"), new BigDecimal("1.5"), numero)))
                .isInstanceOf(CautionBusinessException.class).hasMessageContaining("provisoire");
    }

    // ── Données ──────────────────────────────────────────────────────────────

    private long banque() {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'LT" + n + "', 'Agence', 'BANQUE LT" + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    /** Ligne fonctionnelle générale active : une caution ne peut être créée que si elle a une ligne à consommer. */
    private void ligneActive(long banque, long nature) {
        jdbc.update("INSERT INTO ligne_fonctionnelle (banque_id, nature_ligne_id, actif, date_depart, date_fin, taux, plafond, "
                + "date_creation, date_modification) VALUES (" + banque + ", " + nature + ", true, DATE '2026-01-01', "
                + "DATE '2030-12-31', 1.25, 1000000, now(), now())");
    }

    private long nature(String code) {
        return jdbc.queryForObject("INSERT INTO nature_ligne_fonctionnelle (date_creation, date_modification, code, portee, description, label) "
                + "VALUES (CURRENT_DATE, CURRENT_DATE, '" + code + "', 'GENERALE', 'Test', 'Libellé " + code + "') "
                + "ON CONFLICT (code) DO UPDATE SET description = EXCLUDED.description RETURNING id", Long.class);
    }

    private long marche() {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO marches (actif, created_at, modified_at, montant, banque_id, numero, maitre_douvrage, nom) "
                + "VALUES (true, CURRENT_DATE, CURRENT_DATE, 5000000.00, " + banque() + ", 'LM-" + n + "', 'DPETL', 'Marché " + n
                + "') RETURNING id", Long.class);
    }
}
