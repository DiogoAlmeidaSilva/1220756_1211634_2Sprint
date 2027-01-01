package pt.psoft.g1.psoftg1.usermanagement.services;

public record CreateReaderAccountCommand(Long userId, String username, String passwordHash, String name) {
}
