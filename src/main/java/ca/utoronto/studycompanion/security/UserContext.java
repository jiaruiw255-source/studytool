package ca.utoronto.studycompanion.security;

import java.util.Collection;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

@Component
public class UserContext {
    private final boolean demoMode;
    private final String affiliationClaim;
    private final Collection<String> allowedAffiliations;

    public UserContext(@Value("${app.demo-mode:true}") boolean demoMode,
                       @Value("${app.allowed-affiliation-claim:active_affiliations}") String affiliationClaim,
                       @Value("${app.allowed-affiliations:student,faculty}") String affiliations) {
        this.demoMode = demoMode;
        this.affiliationClaim = affiliationClaim;
        this.allowedAffiliations = java.util.Arrays.stream(affiliations.split(","))
                .map(value -> value.trim().toLowerCase(Locale.ROOT)).toList();
    }

    public String currentUserId() {
        if (demoMode) return "local-demo-user";
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Sign in with an eligible U of T account.");
        }
        Object principal = authentication.getPrincipal();
        Object subject;
        Object affiliations;
        if (principal instanceof OidcUser oidcUser) {
            subject = oidcUser.getSubject();
            affiliations = oidcUser.getClaims().get(affiliationClaim);
        } else if (principal instanceof OAuth2User oauth2User) {
            subject = oauth2User.getAttribute("sub");
            affiliations = oauth2User.getAttribute(affiliationClaim);
        } else {
            throw new AccessDeniedException("The signed-in account has no verified U of T affiliation.");
        }
        if (!(subject instanceof String id) || id.isBlank() || !hasAllowedAffiliation(affiliations)) {
            throw new AccessDeniedException("An active student or faculty affiliation is required.");
        }
        return id;
    }

    public boolean isDemoMode() { return demoMode; }

    private boolean hasAllowedAffiliation(Object value) {
        if (value instanceof String single) {
            return allowedAffiliations.contains(single.toLowerCase(Locale.ROOT));
        }
        if (value instanceof Collection<?> values) {
            return values.stream().filter(String.class::isInstance).map(String.class::cast)
                    .map(item -> item.toLowerCase(Locale.ROOT)).anyMatch(allowedAffiliations::contains);
        }
        return false;
    }
}
