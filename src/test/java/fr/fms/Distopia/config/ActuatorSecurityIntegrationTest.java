package fr.fms.Distopia.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks that the Actuator endpoints are reserved to administrators and that only the needed ones are exposed
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ActuatorSecurityIntegrationTest {

    private static final String CACHES_URL = "/actuator/caches";

    @Autowired
    private MockMvc mockMvc;

    //-----tests for /actuator/caches-----
    @Test
    @DisplayName("GET /actuator/caches - redirects an anonymous visitor to the login")
    void caches_ShouldRedirectAnonymousVisitor() throws Exception {
        mockMvc.perform(get(CACHES_URL)).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("GET /actuator/caches - forbidden for a regular user")
    void caches_ShouldForbidRegularUser() throws Exception {
        mockMvc.perform(get(CACHES_URL).with(user("user").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /actuator/caches - lists the TMDB caches for an admin")
    void caches_ShouldListTmdbCachesForAdmin() throws Exception {
        mockMvc.perform(get(CACHES_URL).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(CacheConfig.TMDB_NOW_PLAYING)))
                .andExpect(content().string(containsString(CacheConfig.TMDB_DETAILS)));
    }

    //-----tests for /actuator/metrics-----
    @Test
    @DisplayName("GET /actuator/metrics/cache.gets - gives the cache hits and misses to an admin")
    void cacheMetrics_ShouldBeAvailableForAdmin() throws Exception {
        mockMvc.perform(get("/actuator/metrics/cache.gets").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"name\":\"cache.gets\"")));
    }

    //-----tests for the exposed endpoints-----
    @Test
    @DisplayName("GET /actuator/env - not exposed, even to an admin")
    void env_ShouldNotBeExposed() throws Exception {
        mockMvc.perform(get("/actuator/env").with(user("admin").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }
}
