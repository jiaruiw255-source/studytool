package ca.utoronto.studycompanion.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

class UserContextTest {
    @AfterEach
    void clearSecurityContext() { SecurityContextHolder.clearContext(); }

    @Test
    void acceptsOnlyAccountsWithAnAllowedActiveAffiliation() {
        DefaultOidcUser principal = principal("utorid-subject-123", List.of("faculty"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "token", List.of()));

        UserContext context = new UserContext(false, "activeAffiliations", "student,faculty");
        assertThat(context.currentUserId()).isEqualTo("utorid-subject-123");
    }

    @Test
    void rejectsAlumniOrAccountsWithoutAnActiveAffiliation() {
        DefaultOidcUser principal = principal("alumni-subject-456", List.of("alumni"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "token", List.of()));

        UserContext context = new UserContext(false, "activeAffiliations", "student,faculty");
        assertThatThrownBy(context::currentUserId).isInstanceOf(AccessDeniedException.class);
    }

    private DefaultOidcUser principal(String subject, List<String> affiliations) {
        Instant now = Instant.now();
        OidcIdToken token = new OidcIdToken("test-token", now, now.plusSeconds(300),
                Map.of("sub", subject, "activeAffiliations", affiliations));
        return new DefaultOidcUser(List.of(), token, "sub");
    }
}
