package staport.finance.gBanque.cautions;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.demandesCaution.controllers.DemandeCautionController;
import staport.finance.gBanque.demandesCaution.controllers.ModeleStandardBanqueCautionController;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ModeleStandardBanqueCautionDto;
import staport.finance.gBanque.demandesCaution.enums.ContexteDemandeCaution;
import jakarta.validation.Validation;
import staport.finance.gBanque.demandesCaution.enums.ModeDepotCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;
import staport.finance.gBanque.exception.customExceptions.DuplicateEntryException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * CRUD des demandes de caution et des modèles standards, et droits partagés Finance / Marchés :
 * les contrôleurs sont appelés à travers leur proxy de sécurité ({@code @PreAuthorize}).
 */
class DemandeEtModeleCautionIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong(960_000);

    @Autowired private DemandeCautionController demandes;
    @Autowired private ModeleStandardBanqueCautionController modeles;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void nettoyer() {
        // base partagée par toute la suite : une autre classe a pu laisser des courriers rattachés à ses demandes
        jdbc.update("DELETE FROM envoi_email_banque");
        jdbc.update("DELETE FROM demande_caution");
        jdbc.update("DELETE FROM modele_standard_caution_banque");
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private static void connecter(String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "testeur", null, Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList()));
    }

    private long banque() {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'DM" + n + "', 'Agence', 'BANQUE " + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private static DemandeCautionCreateDto demande(String reference, ModeleCautionDemande modele) {
        return new DemandeCautionCreateDto(reference, "Marché test",
                new BigDecimal("1000000.00"), null, TypeCautionDemande.PROVISOIRE, new BigDecimal("15000.00"),
                "Maître d'ouvrage", LocalDate.now().plusDays(5), "Meknès", LocalDate.now().plusDays(7), null, modele, ModeDepotCaution.PHYSIQUE);
    }

    private static MockMultipartFile fichier(String nom) {
        return new MockMultipartFile("fichier", nom, "application/pdf", new byte[]{1, 2, 3});
    }

    @Test
    @DisplayName("Directeur Marchés et membre Finance créent et modifient une demande ; la suppression est réservée à l'admin")
    void crudDemandeEtDroits() {
        connecter("DEPT_MARCHES:DIRECTOR");
        DemandeCautionResponseDto creee = demandes.creer(demande("AO-1", ModeleCautionDemande.STANDARD), null, SecurityContextHolder.getContext().getAuthentication()).getBody();
        assertThat(creee).isNotNull();

        connecter("DEPT_Finance:MEMBER");
        DemandeCautionResponseDto modifiee = demandes.modifier(creee.id(), demande("AO-1-BIS", ModeleCautionDemande.STANDARD), null);
        assertThat(modifiee.referenceContexte()).isEqualTo("AO-1-BIS");
        assertThat(modifiee.creePar()).isEqualTo("testeur");
        assertThat(modifiee.statut()).isEqualTo(creee.statut());

        assertThatThrownBy(() -> demandes.supprimer(creee.id())).isInstanceOf(AccessDeniedException.class);

        connecter("SYSTEM_ADMIN");
        demandes.supprimer(creee.id());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM demande_caution", Long.class)).isZero();
    }

    @Test
    @DisplayName("Modèle spécifique : l'exemple existant suffit en modification ; passer en standard retire l'exemple")
    void exempleDemandeEnModification() {
        connecter("DEPT_MARCHES:MEMBER");
        MockMultipartFile exemple = new MockMultipartFile("exempleModele", "exemple.pdf", "application/pdf", new byte[]{9});
        DemandeCautionResponseDto creee = demandes.creer(demande("AO-2", ModeleCautionDemande.SPECIFIQUE), exemple,
                SecurityContextHolder.getContext().getAuthentication()).getBody();
        assertThat(creee.exempleNomFichier()).isEqualTo("exemple.pdf");

        DemandeCautionResponseDto conservee = demandes.modifier(creee.id(), demande("AO-2", ModeleCautionDemande.SPECIFIQUE), null);
        assertThat(conservee.exempleNomFichier()).isEqualTo("exemple.pdf");

        DemandeCautionResponseDto standard = demandes.modifier(creee.id(), demande("AO-2", ModeleCautionDemande.STANDARD), null);
        assertThat(standard.exempleNomFichier()).isNull();

        assertThatThrownBy(() -> demandes.modifier(creee.id(), demande("AO-2", ModeleCautionDemande.SPECIFIQUE), null))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("Le contexte découle du type : provisoire = appel d'offres sans marché G-Banque, autre type = marché acquis obligatoire")
    void contexteDeriveDuType() {
        var validateur = Validation.buildDefaultValidatorFactory().getValidator();
        DemandeCautionCreateDto provisoire = demande("AO-3", ModeleCautionDemande.STANDARD);
        assertThat(validateur.validate(provisoire)).isEmpty();
        assertThat(TypeCautionDemande.PROVISOIRE.contexte()).isEqualTo(ContexteDemandeCaution.APPEL_OFFRES);

        DemandeCautionCreateDto provisoireAvecMarche = new DemandeCautionCreateDto(provisoire.referenceContexte(),
                provisoire.nomMarche(), provisoire.montantMarche(), null, TypeCautionDemande.PROVISOIRE,
                provisoire.montantCaution(), provisoire.maitreOuvrage(), provisoire.dateSouhaitee(), "Meknès", provisoire.dateOuverture(), 1L, provisoire.modeleCaution(), provisoire.modeDepot());
        assertThat(validateur.validate(provisoireAvecMarche)).hasSize(1);

        for (TypeCautionDemande type : new TypeCautionDemande[]{TypeCautionDemande.DEFINITIVE, TypeCautionDemande.AVANCE,
                TypeCautionDemande.RETENUE_GARANTIE}) {
            assertThat(type.contexte()).isEqualTo(ContexteDemandeCaution.MARCHE_ACQUIS);
            DemandeCautionCreateDto sansMarche = new DemandeCautionCreateDto(provisoire.referenceContexte(),
                    provisoire.nomMarche(), provisoire.montantMarche(), null, type, provisoire.montantCaution(),
                    provisoire.maitreOuvrage(), provisoire.dateSouhaitee(), "Meknès", null, null, provisoire.modeleCaution(), provisoire.modeDepot());
            assertThat(validateur.validate(sansMarche)).hasSize(1);
        }

        DemandeCautionCreateDto provisoireSansOuverture = new DemandeCautionCreateDto(provisoire.referenceContexte(),
                provisoire.nomMarche(), provisoire.montantMarche(), null, TypeCautionDemande.PROVISOIRE, provisoire.montantCaution(),
                provisoire.maitreOuvrage(), provisoire.dateSouhaitee(), "Meknès", null, null, provisoire.modeleCaution(), provisoire.modeDepot());
        assertThat(validateur.validate(provisoireSansOuverture)).hasSize(1);

        DemandeCautionCreateDto definitiveAvecOuverture = new DemandeCautionCreateDto(provisoire.referenceContexte(),
                provisoire.nomMarche(), provisoire.montantMarche(), null, TypeCautionDemande.DEFINITIVE, provisoire.montantCaution(),
                provisoire.maitreOuvrage(), provisoire.dateSouhaitee(), "Meknès", provisoire.dateOuverture(), 1L, provisoire.modeleCaution(), provisoire.modeDepot());
        assertThat(validateur.validate(definitiveAvecOuverture)).hasSize(1);

        // Caution diverse : liée à un fournisseur, sans marché G-Banque, sans ouverture, montant du marché facultatif
        assertThat(TypeCautionDemande.DIVERSE.contexte()).isEqualTo(ContexteDemandeCaution.FOURNISSEUR);
        DemandeCautionCreateDto diverse = new DemandeCautionCreateDto(provisoire.referenceContexte(), provisoire.nomMarche(),
                null, "SOTRAMA", TypeCautionDemande.DIVERSE, provisoire.montantCaution(), provisoire.maitreOuvrage(),
                provisoire.dateSouhaitee(), "Meknès", null, null, provisoire.modeleCaution(), provisoire.modeDepot());
        assertThat(validateur.validate(diverse)).isEmpty();
        DemandeCautionCreateDto diverseSansFournisseur = new DemandeCautionCreateDto(provisoire.referenceContexte(), provisoire.nomMarche(),
                null, null, TypeCautionDemande.DIVERSE, provisoire.montantCaution(), provisoire.maitreOuvrage(),
                provisoire.dateSouhaitee(), "Meknès", null, 1L, provisoire.modeleCaution(), provisoire.modeDepot());
        assertThat(validateur.validate(diverseSansFournisseur)).extracting(v -> v.getMessage()).containsExactlyInAnyOrder(
                "Le fournisseur est obligatoire pour une caution diverse",
                "Aucun marché G-Banque ne se rattache à une caution diverse (fournisseur)");
        DemandeCautionCreateDto provisoireSansMontant = new DemandeCautionCreateDto(provisoire.referenceContexte(),
                provisoire.nomMarche(), null, null, TypeCautionDemande.PROVISOIRE, provisoire.montantCaution(),
                provisoire.maitreOuvrage(), provisoire.dateSouhaitee(), "Meknès", provisoire.dateOuverture(), null,
                provisoire.modeleCaution(), provisoire.modeDepot());
        assertThat(validateur.validate(provisoireSansMontant)).extracting(v -> v.getMessage())
                .containsExactly("Le montant du marché est obligatoire");

        DemandeCautionCreateDto sansVille = new DemandeCautionCreateDto(provisoire.referenceContexte(),
                provisoire.nomMarche(), provisoire.montantMarche(), null, TypeCautionDemande.PROVISOIRE, provisoire.montantCaution(),
                provisoire.maitreOuvrage(), provisoire.dateSouhaitee(), " ", provisoire.dateOuverture(), null, provisoire.modeleCaution(), provisoire.modeDepot());
        assertThat(validateur.validate(sansVille)).hasSize(1);
    }

    @Test
    @DisplayName("Un utilisateur hors Finance et Marchés n'accède pas aux demandes")
    void accesRefuseHorsDepartements() {
        connecter("DEPT_TRESORERIE:MEMBER");
        assertThatThrownBy(() -> demandes.consulter(1L)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Modèle standard : changement de banque contrôlé, fichier facultatif en modification, suppression admin")
    void crudModele() {
        long banqueA = banque();
        long banqueB = banque();
        connecter("DEPT_Finance:DIRECTOR");
        ModeleStandardBanqueCautionDto modeleA = modeles.enregistrer(banqueA, fichier("a.pdf"),
                SecurityContextHolder.getContext().getAuthentication()).getBody();
        ModeleStandardBanqueCautionDto modeleB = modeles.enregistrer(banqueB, fichier("b.pdf"),
                SecurityContextHolder.getContext().getAuthentication()).getBody();

        assertThatThrownBy(() -> modeles.modifier(modeleA.id(), banqueB, null)).isInstanceOf(DuplicateEntryException.class);

        connecter("DEPT_MARCHES:MEMBER");
        ModeleStandardBanqueCautionDto remplace = modeles.modifier(modeleA.id(), banqueA, fichier("a-v2.pdf"));
        assertThat(remplace.nomFichier()).isEqualTo("a-v2.pdf");

        ModeleStandardBanqueCautionDto deplace = modeles.modifier(modeleB.id(), banque(), null);
        assertThat(deplace.nomFichier()).isEqualTo("b.pdf");

        assertThatThrownBy(() -> modeles.supprimer(modeleB.id())).isInstanceOf(AccessDeniedException.class);

        connecter("SYSTEM_ADMIN");
        modeles.supprimer(modeleB.id());
        assertThat(modeles.lister()).extracting(ModeleStandardBanqueCautionDto::id).containsExactly(modeleA.id());
    }
}
