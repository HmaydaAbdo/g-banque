package staport.finance.gBanque.demandesCaution.enums;

/**
 * États du circuit interne d'une demande de caution. Ils changent automatiquement au fil des dépôts de scans :
 * aucun déplacement manuel.
 */
public enum StatutDemandeCaution {
    /** Demande enregistrée ; le document à signer par la DT est à imprimer et à signer. */
    A_SIGNER_DT,
    /** Scan signé par la DT déposé ; la DAF choisit la banque de chaque caution et signe. */
    A_SIGNER_DAF,
    /** Banques saisies et scan signé DT + DAF déposé ; le secrétariat remet la demande papier au coursier. */
    A_RECUPERER_SECRETARIAT
}
