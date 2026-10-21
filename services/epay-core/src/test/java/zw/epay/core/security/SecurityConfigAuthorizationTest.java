package zw.epay.core.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.junit.jupiter.api.BeforeEach;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.security.test.context.support.WithMockUser;

@SpringBootTest
@Import({SecurityConfig.class, SecurityConfigAuthorizationTest.ProbeController.class})
class SecurityConfigAuthorizationTest {

    @Autowired
    private ApplicationContext applicationContext;

    private MockMvc mvc;

    @BeforeEach
    void configureMockMvcWithSpringSecurity() {
        mvc = MockMvcBuilders.webAppContextSetup(
                        (org.springframework.web.context.WebApplicationContext) applicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    // Keep the JWT filter inert so these tests isolate the configured role rules.
    @MockitoBean
    private JwtAuthFilter jwtAuthFilter;

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerCannotAccessAdminEndpoints() throws Exception {
        mvc.perform(get("/api/v1/admin/security-probe"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanAccessAdminEndpoints() throws Exception {
        mvc.perform(get("/api/v1/admin/security-probe"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerCannotAccessSettlementEndpoints() throws Exception {
        mvc.perform(get("/api/v1/settlement/security-probe"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "OPERATIONS")
    void operationsCanAccessSettlementEndpoints() throws Exception {
        mvc.perform(get("/api/v1/settlement/security-probe"))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousRequestToPrivilegedEndpointIsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/admin/security-probe"))
                .andExpect(status().isUnauthorized());
    }

    @RestController
    static class ProbeController {
        @GetMapping("/api/v1/admin/security-probe")
        String adminProbe() {
            return "ok";
        }

        @GetMapping("/api/v1/settlement/security-probe")
        String settlementProbe() {
            return "ok";
        }
    }
}
