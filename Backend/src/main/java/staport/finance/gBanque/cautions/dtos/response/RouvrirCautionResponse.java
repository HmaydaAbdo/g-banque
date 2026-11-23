package staport.finance.gBanque.cautions.dtos.response;

/**
 * Réponse de réouverture d'une caution.
 *
 * <p>{@code avertissement} est renseigné lorsque la commission de clôture était déjà réglée :
 * elle est conservée telle quelle et une régularisation reste à traiter avec Finance.
 */
public record RouvrirCautionResponse(
    CautionResponseDto caution,
    String             avertissement
) {}
