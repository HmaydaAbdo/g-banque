package staport.finance.gBanque.demandesCaution.lot;

import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.request.LigneLotDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ControleLigneDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ResultatAnalyseImportDto;

import java.util.List;
import java.util.Map;

/** Création de plusieurs demandes de caution à partir d'un fichier Excel : modèle, analyse, contrôle et création en lot. */
public interface IDemandeCautionLotService {

    /** Fichier Excel modèle, avec les noms de colonnes attendus par l'import. */
    byte[] genererModele();

    /** Lit et nettoie le fichier, signale les anomalies et les doublons. N'enregistre rien. */
    ResultatAnalyseImportDto analyser(MultipartFile fichier);

    /** Valide chaque ligne du lot comme le ferait la création, sans rien enregistrer. */
    List<ControleLigneDto> controler(List<LigneLotDto> lignes);

    /**
     * Crée toutes les demandes dans une seule transaction : si une seule ligne est invalide, aucune demande
     * n'est enregistrée.
     *
     * @param exemples exemples de modèle spécifique, par nom de partie « exemple_&lt;index de la ligne&gt; »
     */
    List<DemandeCautionResponseDto> creerLot(List<DemandeCautionCreateDto> demandes,
                                            Map<String, MultipartFile> exemples, String username);
}
