package staport.finance.gBanque.demandesCaution.dtos.response;

import java.util.List;

/** Contrôle d'une ligne du lot avant création : erreurs bloquantes et doublons éventuels. */
public record ControleLigneDto(int index, List<String> erreurs, DoublonImportDto doublon) {
}
