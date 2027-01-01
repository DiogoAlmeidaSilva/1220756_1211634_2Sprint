package pt.psoft.g1.psoftg1.lendingmanagement.services;

/**
 * CQRS - Command: intention of a reader to return a book. The commentary is optional.
 */
public record ReturnLendingCommand(String lendingNumber, String readerUsername, String commentary,
        long desiredVersion) {
}
