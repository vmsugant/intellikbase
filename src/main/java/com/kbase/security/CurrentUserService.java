package com.kbase.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Resolves the authenticated {@link UserPrincipal} from the security context. Controllers stay free of
 * {@link org.springframework.security.core.annotation.AuthenticationPrincipal}; use this from services for
 * owner-scoped operations (JWT already validated by {@link JwtAuthenticationFilter} for {@code /api/**}).
 */
@Component
public class CurrentUserService {

    /** @return database user id for the current request */
    public Long requireUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof UserPrincipal up) {
            return up.getId();
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
    }
}
