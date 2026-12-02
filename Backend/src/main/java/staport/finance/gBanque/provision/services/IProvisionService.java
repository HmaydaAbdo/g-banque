package staport.finance.gBanque.provision.services;

import java.util.List;
import staport.finance.gBanque.reports.export.FormatExport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.provision.dtos.ProvisionRequestDto;
import staport.finance.gBanque.provision.dtos.ProvisionResponseDto;
import staport.finance.gBanque.provision.dtos.ProvisionSearchDto;

/**
 * Contrat de service pour le module Provision.
 *
 * <p>Le contrôleur, et tout autre module consommateur, injectent uniquement cette interface (DIP).
 * La classe concrète {@link ProvisionServiceImpl} n'est jamais référencée depuis l'extérieur du
 * module — voir {@code architecture.md}, "Encapsulation des domaines".
 */
public interface IProvisionService {

    ProvisionResponseDto createProvision(ProvisionRequestDto requestDto);

    ProvisionResponseDto updateProvision(Long id, ProvisionRequestDto requestDto);

    Page<ProvisionResponseDto> searchProvision(ProvisionSearchDto searchDto, Pageable pageable);

    ProvisionResponseDto getById(Long id);

    void deleteProvision(Long id);

    /** Export PDF ou Excel de la liste filtrée, avec les colonnes demandées ({@code null} : toutes). */
    byte[] exporter(ProvisionSearchDto searchDto, FormatExport format, List<String> colonnes);
}
