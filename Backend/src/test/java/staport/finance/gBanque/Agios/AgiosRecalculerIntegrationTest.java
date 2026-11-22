package staport.finance.gBanque.Agios;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-47 : le seul point d'entrée du calcul des agios est le recalcul déclenché depuis la liste des agios ; l'ancien
 * écran « Calcul des agios » (périodes calculées, détail, exports, clôture) n'a plus de point d'accès.
 */
class AgiosRecalculerIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Le recalcul est accessible à un administrateur et refusé sans connexion")
    void recalculer_acces() throws Exception {
        mockMvc.perform(post("/agios/calcul/recalculer")).andExpect(status().isForbidden());
        mockMvc.perform(post("/agios/calcul/recalculer").cookie(admin())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Les consultations, exports et la clôture de l'ancien écran n'existent plus")
    void ancienEcran_pointsDAccesSupprimes() throws Exception {
        Cookie admin = admin();
        for (String url : new String[]{"/agios/calcul/types", "/agios/calcul/trimestres", "/agios/calcul/detail",
                "/agios/calcul/detail/aggregates", "/agios/calcul/detail/marches", "/agios/calcul/trimestres/export/pdf",
                "/agios/calcul/detail/export/pdf"}) {
            mockMvc.perform(get(url).cookie(admin)).andExpect(status().is4xxClientError());
        }
        mockMvc.perform(post("/agios/calcul/banque/1/recalculer/1/2026").cookie(admin)).andExpect(status().is4xxClientError());
        mockMvc.perform(post("/agios/calcul/banque/1/type/FACTORING/cloturer/1/2026").cookie(admin)).andExpect(status().is4xxClientError());
    }

    private Cookie admin() throws Exception {
        String username = "it-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        return mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
    }
}
