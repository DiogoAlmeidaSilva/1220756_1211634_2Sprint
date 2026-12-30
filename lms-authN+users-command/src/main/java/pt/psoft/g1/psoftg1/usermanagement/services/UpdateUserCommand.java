package pt.psoft.g1.psoftg1.usermanagement.services;

import java.util.Set;

/**
 * CQRS - Command: intention to change an existing user. Null fields are left unchanged.
 */
public record UpdateUserCommand(Long id, String name, String username, String password, Set<String> authorities) {
}
