package staport.finance.gBanque.demandesCaution.dtos.response;

import java.time.Instant;

public record ModeleStandardBanqueCautionDto(
        Long id,
        Long banqueId,
        String banqueNom,
        String nomFichier,
        String typeContenu,
        Instant createdAt
) { }
