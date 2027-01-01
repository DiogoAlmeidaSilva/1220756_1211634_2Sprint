package pt.psoft.g1.psoftg1.usermanagement.model;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

public record AuthenticatedUser(String username, boolean librarian) {

    /**
     * The subject of the tokens issued by lms-authN+users is "id,username".
     */
    public static AuthenticatedUser from(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt))
            throw new AccessDeniedException("User is not logged in");

        final String[] subject = jwt.getSubject().split(",", 2);
        if (subject.length != 2)
            throw new AccessDeniedException("User is not logged in");

        final boolean librarian = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + Role.LIBRARIAN));
        return new AuthenticatedUser(subject[1], librarian);
    }
}
