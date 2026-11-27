package ca.utoronto.studycompanion.api;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.web.csrf.CsrfToken;
import ca.utoronto.studycompanion.security.UserContext;

@RestController
public class SessionController {
    private final UserContext userContext;

    public SessionController(UserContext userContext) { this.userContext = userContext; }

    @GetMapping("/api/session")
    public Map<String, Object> session() {
        String userId = userContext.currentUserId();
        return Map.of("signedIn", true, "demoMode", userContext.isDemoMode(),
                "displayName", userContext.isDemoMode() ? "Local demo learner" : userId);
    }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("status", "ok"); }

    @GetMapping("/api/csrf")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken());
    }
}
