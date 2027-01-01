package pt.psoft.g1.psoftg1.lendingmanagement.services;

/**
 * CQRS - Command: intention to lend a book to a reader.
 */
public record CreateLendingCommand(String isbn, String readerNumber) {
}
