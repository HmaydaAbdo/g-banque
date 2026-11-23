package staport.finance.gBanque.demandesCaution.dtos.response;

import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Dossier de signature : le document imprimé, ses demandes, ses scans et ses courriers. */
public record DossierSignatureDto(
        Long id,
        StatutDemandeCaution statut,
        String creePar,
        Instant createdAt,
        BigDecimal total,
        List<DemandeCautionResponseDto> demandes,
        ScanDossierDto scanDt,
        ScanDossierDto scanSigne,
        List<EnvoiEmailBanqueDto> envois
) {
}
