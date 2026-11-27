package ca.utoronto.studycompanion;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
        "spring.profiles.active=prod",
        "spring.datasource.url=jdbc:h2:mem:studycompanion-production-security-test;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.security.oauth2.client.registration.utoronto.client-id=test-client",
        "spring.security.oauth2.client.registration.utoronto.client-secret=test-secret",
        "spring.security.oauth2.client.registration.utoronto.provider=utoronto",
        "spring.security.oauth2.client.registration.utoronto.authorization-grant-type=authorization_code",
        "spring.security.oauth2.client.registration.utoronto.scope=openid,profile,email",
        "spring.security.oauth2.client.provider.utoronto.authorization-uri=https://identity.test/authorize",
        "spring.security.oauth2.client.provider.utoronto.token-uri=https://identity.test/token",
        "spring.security.oauth2.client.provider.utoronto.jwk-set-uri=https://identity.test/jwks",
        "spring.security.oauth2.client.provider.utoronto.user-info-uri=https://identity.test/userinfo",
        "spring.security.oauth2.client.provider.utoronto.user-name-attribute=sub",
        "UTORONTO_OIDC_ISSUER_URI=https://identity.test",
        "UTORONTO_OIDC_CLIENT_ID=test-client",
        "UTORONTO_OIDC_CLIENT_SECRET=test-secret",
        "UTORONTO_AFFILIATION_CLAIM=active_affiliations",
        "FILE_STORAGE_PATH=target/production-security-test-uploads"
})
@AutoConfigureMockMvc
class ProductionSecurityTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean ClientRegistrationRepository clientRegistrations;

    @Test
    void productionApiRequiresCsrfTokenForCourseChanges() throws Exception {
        mvc.perform(post("/api/courses").with(eligibleLearner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Secure course","courseCode":"SEC100","description":""}
                                """))
                .andExpect(status().isForbidden());

        MvcResult csrfResponse = mvc.perform(get("/api/csrf").with(eligibleLearner()))
                .andExpect(status().isOk()).andExpect(cookie().exists("XSRF-TOKEN")).andReturn();
        JsonNode body = json.readTree(csrfResponse.getResponse().getContentAsString());
        Cookie csrfCookie = csrfResponse.getResponse().getCookie("XSRF-TOKEN");
        mvc.perform(post("/api/courses").with(eligibleLearner()).cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", body.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Secure course","courseCode":"SEC100","description":""}
                                """))
                .andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor eligibleLearner() {
        return oidcLogin().idToken(token -> token.claim("active_affiliations", List.of("student")));
    }
}
