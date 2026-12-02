package staport.finance.gBanque.impayees.service;

import java.util.List;
import staport.finance.gBanque.reports.export.FormatExport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.impayees.dtos.ImpayeeRequestDto;
import staport.finance.gBanque.impayees.dtos.ImpayeeResponseDto;
import staport.finance.gBanque.impayees.dtos.ImpayeeSearchDto;

/**
 * Contrat de service pour le module Impayées.
 *
 * <p>Le contrôleur, et tout autre module consommateur, injectent uniquement cette interface
 * (DIP). La classe concrète {@link ImpayeeServiceImpl} n'est jamais référencée depuis
 * l'extérieur du module — voir {@code architecture.md}, "Encapsulation des domaines".
 */
public interface IImpayeeService {

    ImpayeeResponseDto createImpayee(ImpayeeRequestDto requestDto);

    ImpayeeResponseDto getById(Long id);

    Page<ImpayeeResponseDto> searchImpayees(ImpayeeSearchDto searchDto, Pageable pageable);

    ImpayeeResponseDto updateImpayee(Long id, ImpayeeRequestDto requestDto);

    void deleteImpayee(Long id);

    /**
     * Exporte en PDF l'intégralité des impayées correspondant aux critères fournis (mêmes filtres
     * que {@link #searchImpayees}) — sans pagination : le fichier contient tous les résultats
     * filtrés, pas seulement la page actuellement affichée à l'écran.
     */
    /** Export PDF ou Excel de la liste filtrée, avec les colonnes demandées ({@code null} : toutes). */
    byte[] exporter(ImpayeeSearchDto searchDto, FormatExport format, List<String> colonnes);
}
