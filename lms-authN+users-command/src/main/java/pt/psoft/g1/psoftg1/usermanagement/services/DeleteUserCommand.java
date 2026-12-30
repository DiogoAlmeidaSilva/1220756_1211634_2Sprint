package pt.psoft.g1.psoftg1.usermanagement.services;

/**
 * CQRS - Command: intention to delete (disable) a user.
 */
public record DeleteUserCommand(Long id) {
}
