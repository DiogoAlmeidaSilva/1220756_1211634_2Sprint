package pt.psoft.g1.psoftg1.usermanagement.services;

/**
 * CQRS - Command: intention to register a new user.
 */
public record CreateUserCommand(String username, String password, String name, String role) {
}
