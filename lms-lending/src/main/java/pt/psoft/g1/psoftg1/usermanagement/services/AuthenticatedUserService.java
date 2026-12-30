package pt.psoft.g1.psoftg1.usermanagement.services;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.usermanagement.model.Role;

/**
 * Reads the user from the token issued by lms-authN+users.
 */
@Service
public class AuthenticatedUserService {

    public String getUsername(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt))
            throw new AccessDeniedException("User is not logged in");

        // the subject is "id,username"
        final String[] subject = String.valueOf(jwt.getSubject()).split(",", 2);
        if (subject.length < 2)
            throw new AccessDeniedException("User is not logged in");
        return subject[1];
    }

    public boolean isLibrarian(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + Role.LIBRARIAN).equals(authority.getAuthority()));
    }
}
