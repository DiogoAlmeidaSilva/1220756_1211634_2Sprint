package pt.psoft.g1.psoftg1.usermanagement.services;

/**
 * CQRS - Command: intention to disable the account of a reader whose membership is being closed
 */
public record DisableReaderAccountCommand(String closureId, Long accountId, String username) {
}
