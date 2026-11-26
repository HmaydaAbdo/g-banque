package staport.finance.gBanque.demandesCaution.lot;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.demandesCaution.dtos.response.DateSouhaiteeProposeeDto;
import staport.finance.gBanque.demandesCaution.services.DateSouhaiteeRegle;
import staport.finance.gBanque.cautions.services.ICautionService;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.request.LigneLotDto;
import staport.finance.gBanque.demandesCaution.dtos.response.AnomalieImportDto;
import staport.finance.gBanque.demandesCaution.dtos.response.CautionExistanteDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ControleLigneDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeExistanteDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DoublonImportDto;
import staport.finance.gBanque.demandesCaution.dtos.response.LigneImportDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ResultatAnalyseImportDto;
import staport.finance.gBanque.demandesCaution.enums.ContexteDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;
import staport.finance.gBanque.demandesCaution.lot.FichierExcelLu.Cellule;
import staport.finance.gBanque.demandesCaution.lot.FichierExcelLu.LigneBrute;
import staport.finance.gBanque.demandesCaution.mappers.DemandeCautionMapper;
import staport.finance.gBanque.demandesCaution.repositories.DemandeCautionRepository;
import staport.finance.gBanque.demandesCaution.services.IDemandeCautionService;
import staport.finance.gBanque.exception.customExceptions.FileStorageException;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.marches.service.IMarcheService;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class DemandeCautionLotService implements IDemandeCautionLotService {

    private static final Logger log = LoggerFactory.getLogger(DemandeCautionLotService.class);

    /** GBAN-74 : l'import Excel ne crée que des cautions provisoires ; les autres natures se saisissent une par une. */
    static final String IMPORT_PROVISOIRE_SEULEMENT = "L'import Excel ne crée que des demandes de caution provisoire.";

    private static final Pattern ESPACES = Pattern.compile("\\s+");
    /** Origine des numéros de série de date d'Excel (système 1900). */
    private static final LocalDate ORIGINE_EXCEL = LocalDate.of(1899, 12, 30);
    private static final List<DateTimeFormatter> FORMATS_DATE = List.of(
            format("d/M/uuuu"), format("d-M-uuuu"), format("d.M.uuuu"), format("uuuu-M-d"));
    private static final int MONTANT_CHIFFRES_MAX = 17;

    private final LecteurFichierDemandesExcel lecteur;
    private final ModeleImportExcelGenerateur generateurModele;
    private final IDemandeCautionService demandeService;
    private final DemandeCautionRepository repository;
    private final DemandeCautionMapper mapper;
    private final ICautionService cautionService;
    private final IMarcheService marcheService;
    private final Validator validator;
    private final DateSouhaiteeRegle dateSouhaiteeRegle;

    public DemandeCautionLotService(LecteurFichierDemandesExcel lecteur, ModeleImportExcelGenerateur generateurModele,
                                    IDemandeCautionService demandeService, DemandeCautionRepository repository,
                                    DemandeCautionMapper mapper, ICautionService cautionService,
                                    IMarcheService marcheService, Validator validator, DateSouhaiteeRegle dateSouhaiteeRegle) {
        this.lecteur = lecteur;
        this.generateurModele = generateurModele;
        this.demandeService = demandeService;
        this.repository = repository;
        this.mapper = mapper;
        this.cautionService = cautionService;
        this.marcheService = marcheService;
        this.validator = validator;
        this.dateSouhaiteeRegle = dateSouhaiteeRegle;
    }

    private static DateTimeFormatter format(String motif) {
        return DateTimeFormatter.ofPattern(motif, Locale.FRANCE).withResolverStyle(ResolverStyle.STRICT);
    }

    // ── Modèle ────────────────────────────────────────────────────────────────

    @Override
    public byte[] genererModele() {
        return generateurModele.generer();
    }

    // ── Analyse du fichier ────────────────────────────────────────────────────

    @Override
    public ResultatAnalyseImportDto analyser(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new ValidationException("Aucun fichier reçu. Choisissez le fichier Excel à importer.");
        }
        String nom = fichier.getOriginalFilename() != null ? fichier.getOriginalFilename().toLowerCase(Locale.ROOT) : "";
        if (!nom.endsWith(".xlsx")) {
            throw new ValidationException("Format non pris en charge : enregistrez le fichier au format Excel (.xlsx). "
                    + "Les fichiers .xls, .xlsm et .csv ne sont pas acceptés.");
        }
        FichierExcelLu lu = lireFichier(fichier);
        if (lu.colonnes().isEmpty()) {
            throw new ValidationException("Aucun en-tête de colonnes trouvé dans les 30 premières lignes de la feuille "
                    + "(une ligne d'en-têtes porte au moins deux cellules remplies). Téléchargez le modèle Excel pour reprendre l'ordre exact.");
        }

        List<LigneBrute> lignes = new ArrayList<>();
        int exemplesIgnores = 0;
        for (LigneBrute brute : lu.lignes()) {
            if (estLigneExemple(brute)) {
                exemplesIgnores++;
            } else {
                lignes.add(brute);
            }
        }
        if (lignes.isEmpty()) {
            throw new ValidationException("Le fichier ne contient aucune ligne de demande"
                    + (exemplesIgnores > 0 ? " (seule la ligne d'exemple est présente)." : "."));
        }

        Map<String, List<Integer>> parReference = new HashMap<>();
        for (LigneBrute brute : lignes) {
            String reference = cleReference(texte(brute.valeurs().get(ColonneImportDemande.NUMERO_APPEL_OFFRES)));
            if (!reference.isEmpty()) {
                parReference.computeIfAbsent(reference, cle -> new ArrayList<>()).add(brute.numero());
            }
        }
        List<LigneImportDto> resultat = lignes.stream().map(brute -> convertir(brute, parReference)).toList();
        log.info("Import Excel analysé — {} ligne(s), {} colonne(s) lue(s) par position", resultat.size(), lu.colonnes().size());
        return new ResultatAnalyseImportDto(resultat, exemplesIgnores, dateSouhaiteeRegle.delaiJoursOuvres());
    }

    private FichierExcelLu lireFichier(MultipartFile fichier) {
        Path temporaire = null;
        try {
            temporaire = Files.createTempFile("import-demandes-", ".xlsx");
            fichier.transferTo(temporaire);
            return lecteur.lire(temporaire.toFile());
        } catch (IOException ex) {
            throw new FileStorageException("Impossible de lire le fichier envoyé.", ex);
        } finally {
            if (temporaire != null) {
                try {
                    Files.deleteIfExists(temporaire);
                } catch (IOException ex) {
                    log.warn("Fichier temporaire d'import non supprimé : {}", temporaire, ex);
                }
            }
        }
    }

    private boolean estLigneExemple(LigneBrute brute) {
        String numero = ColonneImportDemande.cle(texte(brute.valeurs().get(ColonneImportDemande.NUMERO_APPEL_OFFRES)));
        return numero.startsWith(ModeleImportExcelGenerateur.MARQUEUR_EXEMPLE.toLowerCase(Locale.ROOT));
    }

    // ── Conversion d'une ligne ────────────────────────────────────────────────

    private LigneImportDto convertir(LigneBrute brute, Map<String, List<Integer>> parReference) {
        List<AnomalieImportDto> anomalies = new ArrayList<>();
        List<String> corrections = new ArrayList<>();
        Map<ColonneImportDemande, Cellule> valeurs = brute.valeurs();

        String numero = lireTexte(valeurs.get(ColonneImportDemande.NUMERO_APPEL_OFFRES), ColonneImportDemande.NUMERO_APPEL_OFFRES,
                "numeroAppelOffres", 100, false, anomalies, corrections);
        String objet = lireTexte(valeurs.get(ColonneImportDemande.OBJET), ColonneImportDemande.OBJET,
                "objet", 255, false, anomalies, corrections);
        String ville = lireTexte(valeurs.get(ColonneImportDemande.VILLE_EXECUTION), ColonneImportDemande.VILLE_EXECUTION,
                "villeExecution", 100, true, anomalies, corrections);
        String maitre = lireTexte(valeurs.get(ColonneImportDemande.MAITRE_OUVRAGE), ColonneImportDemande.MAITRE_OUVRAGE,
                "maitreOuvrage", 255, false, anomalies, corrections);
        BigDecimal budget = lireMontant(valeurs.get(ColonneImportDemande.BUDGET), ColonneImportDemande.BUDGET,
                "budget", anomalies, corrections);
        BigDecimal montant = lireMontant(valeurs.get(ColonneImportDemande.MONTANT_DEMANDE), ColonneImportDemande.MONTANT_DEMANDE,
                "montantDemande", anomalies, corrections);
        LocalDate ouverture = lireDate(valeurs.get(ColonneImportDemande.DATE_OUVERTURE), ColonneImportDemande.DATE_OUVERTURE,
                "dateOuverture", true, anomalies);
        LocalDate souhaitee = lireDate(valeurs.get(ColonneImportDemande.DATE_SOUHAITEE), ColonneImportDemande.DATE_SOUHAITEE,
                "dateSouhaitee", false, anomalies);

        LocalDate aujourdhui = LocalDate.now();
        if (numero.contains(" ")) {
            anomalies.add(new AnomalieImportDto("numeroAppelOffres",
                    "Le numéro contient des espaces : vérifiez qu'il ne comporte pas de texte parasite.", false));
        }
        if (ouverture != null && ouverture.isBefore(aujourdhui)) {
            anomalies.add(new AnomalieImportDto("dateOuverture", "La date d'ouverture est déjà passée.", false));
        }
        if (budget != null && montant != null && montant.compareTo(budget) > 0) {
            anomalies.add(new AnomalieImportDto("montantDemande", "Le montant demandé dépasse le budget.", false));
        }
        souhaitee = controlerDateSouhaitee(souhaitee, ouverture, aujourdhui, anomalies, corrections);

        DoublonImportDto doublon = chercherDoublon(numero, true,
                parReference.getOrDefault(cleReference(numero), List.of()).stream()
                        .filter(autre -> autre != brute.numero()).toList());
        return new LigneImportDto(brute.numero(), numero, objet, budget, ville, ouverture, maitre, montant, souhaitee,
                anomalies, corrections, doublon);
    }

    /**
     * Date souhaitée fournie par le fichier : contrôlée (pas dans le passé, avant l'ouverture, urgence signalée).
     * Absente : proposée selon la règle des jours ouvrés (GBAN-80) quand l'ouverture est connue et à venir, sinon
     * laissée vide et saisie à l'étape « Compléter ».
     */
    private LocalDate controlerDateSouhaitee(LocalDate souhaitee, LocalDate ouverture, LocalDate aujourdhui,
                                             List<AnomalieImportDto> anomalies, List<String> corrections) {
        if (souhaitee == null) {
            if (ouverture == null || ouverture.isBefore(aujourdhui)) {
                return null;
            }
            DateSouhaiteeProposeeDto proposition = dateSouhaiteeRegle.proposer(ouverture);
            corrections.add("Date souhaitée proposée : " + proposition.delaiJoursOuvres() + " jours ouvrés avant l'ouverture.");
            signalerUrgence(proposition.urgente(), proposition.delaiJoursOuvres(), anomalies);
            return proposition.dateSouhaitee();
        }
        if (souhaitee.isBefore(aujourdhui)) {
            anomalies.add(new AnomalieImportDto("dateSouhaitee", "La date souhaitée ne peut pas être dans le passé.", true));
        } else if (ouverture != null && !souhaitee.isBefore(ouverture)) {
            anomalies.add(new AnomalieImportDto("dateSouhaitee", "La date souhaitée doit être antérieure à la date d'ouverture.", true));
        } else {
            signalerUrgence(dateSouhaiteeRegle.estUrgente(ouverture, souhaitee), dateSouhaiteeRegle.delaiJoursOuvres(), anomalies);
        }
        return souhaitee;
    }

    private static void signalerUrgence(boolean urgente, int delai, List<AnomalieImportDto> anomalies) {
        if (urgente) {
            anomalies.add(new AnomalieImportDto("dateSouhaitee",
                    "Moins de " + delai + " jours ouvrés avant l'ouverture : demande urgente.", false));
        }
    }

    private String lireTexte(Cellule cellule, ColonneImportDemande colonne, String champ, int maximum, boolean ville,
                             List<AnomalieImportDto> anomalies, List<String> corrections) {
        String brut = texte(cellule);
        String propre = nettoyer(brut);
        if (!propre.equals(brut)) {
        }
        if (ville && !propre.isEmpty()) {
            String harmonise = harmoniserVille(propre);
            if (!harmonise.equals(propre)) {
                propre = harmonise;
            }
        }
        if (propre.isEmpty()) {
            anomalies.add(new AnomalieImportDto(champ, "« " + colonne.libelle() + " » est obligatoire.", true));
        } else if (propre.length() > maximum) {
            anomalies.add(new AnomalieImportDto(champ, "« " + colonne.libelle() + " » dépasse " + maximum
                    + " caractères (" + propre.length() + ").", true));
        }
        return propre;
    }

    private BigDecimal lireMontant(Cellule cellule, ColonneImportDemande colonne, String champ,
                                   List<AnomalieImportDto> anomalies, List<String> corrections) {
        if (cellule == null || cellule.vide()) {
            anomalies.add(new AnomalieImportDto(champ, "« " + colonne.libelle() + " » est obligatoire.", true));
            return null;
        }
        BigDecimal valeur = cellule.nombre() != null ? BigDecimal.valueOf(cellule.nombre()) : analyserNombre(cellule.texte());
        if (valeur == null) {
            anomalies.add(new AnomalieImportDto(champ, "« " + colonne.libelle() + " » n'est pas un nombre : « "
                    + nettoyer(cellule.texte()) + " ».", true));
            return null;
        }
        if (valeur.scale() > 2) {
            valeur = valeur.setScale(2, RoundingMode.HALF_UP);
            ajouter(corrections, "Montants arrondis à 2 décimales.");
        }
        valeur = valeur.setScale(2, RoundingMode.UNNECESSARY);
        if (valeur.signum() <= 0) {
            anomalies.add(new AnomalieImportDto(champ, "« " + colonne.libelle() + " » doit être supérieur à 0.", true));
        } else if (valeur.precision() - valeur.scale() > MONTANT_CHIFFRES_MAX) {
            anomalies.add(new AnomalieImportDto(champ, "« " + colonne.libelle() + " » est trop grand.", true));
        }
        return valeur;
    }

    /** Nombre saisi en texte : « 800 000 », « 1.234.567,89 », « 800000 MAD »… */
    private BigDecimal analyserNombre(String texte) {
        String brut = texte == null ? "" : texte.replaceAll("(?i)mad|dh", "").replaceAll("[\\s\\u00A0]", "");
        if (brut.contains(",") && brut.contains(".")) {
            boolean virguleDecimale = brut.lastIndexOf(',') > brut.lastIndexOf('.');
            brut = virguleDecimale ? brut.replace(".", "").replace(',', '.') : brut.replace(",", "");
        } else {
            brut = brut.replace(',', '.');
        }
        try {
            return brut.isEmpty() ? null : new BigDecimal(brut);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private LocalDate lireDate(Cellule cellule, ColonneImportDemande colonne, String champ, boolean obligatoire,
                               List<AnomalieImportDto> anomalies) {
        if (cellule == null || cellule.vide()) {
            if (obligatoire) {
                anomalies.add(new AnomalieImportDto(champ, "« " + colonne.libelle() + " » est obligatoire.", true));
            }
            return null;
        }
        LocalDate date = cellule.nombre() != null ? dateDepuisSerie(cellule.nombre()) : dateDepuisTexte(cellule.texte());
        if (date == null || date.getYear() < 2000 || date.getYear() > 2100) {
            anomalies.add(new AnomalieImportDto(champ, "« " + colonne.libelle() + " » n'est pas une date valide : « "
                    + (cellule.texte() != null ? nettoyer(cellule.texte()) : "") + " ».", true));
            return null;
        }
        return date;
    }

    private LocalDate dateDepuisSerie(double serie) {
        return serie < 1 || serie > 80000 ? null : ORIGINE_EXCEL.plusDays((long) Math.floor(serie));
    }

    private LocalDate dateDepuisTexte(String texte) {
        String propre = nettoyer(texte);
        for (DateTimeFormatter format : FORMATS_DATE) {
            try {
                return LocalDate.parse(propre, format);
            } catch (DateTimeParseException ex) {
                // format suivant
            }
        }
        return null;
    }

    private String texte(Cellule cellule) {
        if (cellule == null) {
            return "";
        }
        Double nombre = cellule.nombre();
        if (nombre != null && nombre == Math.rint(nombre) && Math.abs(nombre) < 1e15) {
            return String.valueOf(nombre.longValue());
        }
        return cellule.texte() == null ? "" : cellule.texte();
    }

    private static String nettoyer(String texte) {
        return texte == null ? "" : ESPACES.matcher(texte.replace(' ', ' ')).replaceAll(" ").trim();
    }

    /** Majuscule à l'initiale de chaque mot : « El kelaa sraghna » → « El Kelaa Sraghna ». */
    private static String harmoniserVille(String ville) {
        StringBuilder sortie = new StringBuilder();
        boolean debutMot = true;
        for (char caractere : ville.toLowerCase(Locale.ROOT).toCharArray()) {
            sortie.append(debutMot ? Character.toUpperCase(caractere) : caractere);
            debutMot = caractere == ' ' || caractere == '-' || caractere == '\'' || caractere == '’';
        }
        return sortie.toString();
    }

    private static void ajouter(List<String> liste, String valeur) {
        if (!liste.contains(valeur)) {
            liste.add(valeur);
        }
    }

    private static String cleReference(String reference) {
        return ColonneImportDemande.cle(reference).replace(" ", "");
    }

    // ── Doublons ──────────────────────────────────────────────────────────────

    private DoublonImportDto chercherDoublon(String reference, boolean avecCautions, List<Integer> autresLignes) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        List<DemandeExistanteDto> demandes = repository.findByReference(reference).stream().map(mapper::toDto)
                .map(d -> new DemandeExistanteDto(d.id(), d.referenceContexte(), d.nomMarche(), d.typeCaution(),
                        d.montantCaution(), d.dateSouhaitee(), d.statut(), d.creePar()))
                .toList();
        List<CautionExistanteDto> cautions = avecCautions
                ? cautionService.rechercherParNumeroAppelOffres(reference).stream()
                .map(c -> new CautionExistanteDto(c.id(), c.numeroCaution(), c.banqueNom(), c.montant(), c.dateDePrise(),
                        Boolean.TRUE.equals(c.actif())))
                .toList()
                : List.of();
        DoublonImportDto doublon = new DoublonImportDto(demandes, cautions, autresLignes);
        return doublon.vide() ? null : doublon;
    }

    // ── Contrôle du lot ───────────────────────────────────────────────────────

    @Override
    public List<ControleLigneDto> controler(List<LigneLotDto> lignes) {
        verifierTaille(lignes == null ? 0 : lignes.size());
        Map<String, List<Integer>> parReference = new HashMap<>();
        for (int i = 0; i < lignes.size(); i++) {
            DemandeCautionCreateDto demande = lignes.get(i).demande();
            if (demande != null && demande.referenceContexte() != null) {
                parReference.computeIfAbsent(cleReference(demande.referenceContexte()), cle -> new ArrayList<>()).add(i + 1);
            }
        }
        List<ControleLigneDto> resultat = new ArrayList<>();
        for (int i = 0; i < lignes.size(); i++) {
            LigneLotDto ligne = lignes.get(i);
            DemandeCautionCreateDto demande = ligne.demande();
            List<String> erreurs = erreurs(ligne);
            DoublonImportDto doublon = null;
            if (demande != null && demande.referenceContexte() != null) {
                int numero = i + 1;
                doublon = chercherDoublon(demande.referenceContexte(),
                        demande.typeCaution() != null && demande.typeCaution().contexte()
                                == ContexteDemandeCaution.APPEL_OFFRES,
                        parReference.getOrDefault(cleReference(demande.referenceContexte()), List.of()).stream()
                                .filter(autre -> autre != numero).toList());
            }
            resultat.add(new ControleLigneDto(i, erreurs, doublon));
        }
        return resultat;
    }

    private List<String> erreurs(LigneLotDto ligne) {
        DemandeCautionCreateDto demande = ligne.demande();
        if (demande == null) {
            return List.of("La demande est obligatoire.");
        }
        TreeSet<String> erreurs = new TreeSet<>();
        for (ConstraintViolation<DemandeCautionCreateDto> violation : validator.validate(demande)) {
            erreurs.add(violation.getMessage());
        }
        if (demande.typeCaution() != null && demande.typeCaution() != TypeCautionDemande.PROVISOIRE) {
            erreurs.add(IMPORT_PROVISOIRE_SEULEMENT);
        }
        if (demande.marcheId() != null) {
            try {
                if (!marcheService.findOrThrow(demande.marcheId()).isActif()) {
                    erreurs.add("Le marché sélectionné est archivé et ne peut pas recevoir de demande.");
                }
            } catch (ResourceNotFoundException ex) {
                erreurs.add("Le marché sélectionné est introuvable.");
            }
        }
        if (demande.modeleCaution() == ModeleCautionDemande.SPECIFIQUE && !ligne.exempleJoint()) {
            erreurs.add("Joignez l'exemple du modèle spécifique choisi.");
        } else if (demande.modeleCaution() == ModeleCautionDemande.STANDARD && ligne.exempleJoint()) {
            erreurs.add("Un exemple joint n'est accepté que pour un modèle spécifique.");
        }
        return List.copyOf(erreurs);
    }

    private void verifierTaille(int nombre) {
        if (nombre == 0) {
            throw new ValidationException("Le lot ne contient aucune demande.");
        }
        if (nombre > LecteurFichierDemandesExcel.LIGNES_MAX) {
            throw new ValidationException("Un lot contient au plus " + LecteurFichierDemandesExcel.LIGNES_MAX + " demandes.");
        }
    }

    // ── Création du lot ───────────────────────────────────────────────────────

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<DemandeCautionResponseDto> creerLot(List<DemandeCautionCreateDto> demandes,
                                                   Map<String, MultipartFile> exemples, String username) {
        verifierTaille(demandes == null ? 0 : demandes.size());
        List<LigneLotDto> lignes = new ArrayList<>();
        for (int i = 0; i < demandes.size(); i++) {
            MultipartFile exemple = exemples.get(nomPartieExemple(i));
            lignes.add(new LigneLotDto(demandes.get(i), exemple != null && !exemple.isEmpty()));
        }
        List<String> problemes = new ArrayList<>();
        for (int i = 0; i < lignes.size(); i++) {
            List<String> erreurs = erreurs(lignes.get(i));
            if (!erreurs.isEmpty()) {
                problemes.add("Ligne " + (i + 1) + " : " + String.join(", ", erreurs));
            }
        }
        if (!problemes.isEmpty()) {
            throw new ValidationException("Aucune demande n'a été créée. " + String.join(" — ", problemes));
        }
        List<DemandeCautionResponseDto> creees = new ArrayList<>();
        for (int i = 0; i < demandes.size(); i++) {
            // Chaque création passe par le service des demandes (audit, règles, journal) et partage cette transaction.
            creees.add(demandeService.creer(demandes.get(i), exemples.get(nomPartieExemple(i)), username));
        }
        log.info("Lot de demandes de caution créé — {} demande(s), auteur: {}", creees.size(), username);
        return creees;
    }

    /** Nom de la partie multipart portant l'exemple de la ligne d'index donné. */
    static String nomPartieExemple(int index) {
        return "exemple_" + index;
    }
}
