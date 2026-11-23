package staport.finance.gBanque.emails;

/** Fichier joint à un courrier électronique. */
public record PieceJointeEmail(String nom, String typeContenu, byte[] contenu) {
}
