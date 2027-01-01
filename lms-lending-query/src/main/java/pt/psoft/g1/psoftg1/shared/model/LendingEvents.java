package pt.psoft.g1.psoftg1.shared.model;

/**
 * Events published by lms-lending-command.
 */
public interface LendingEvents {
    String EXCHANGE = "LMS.lendings";
    String SEED_QUEUE = EXCHANGE + ".seed";

    String LENDING_CREATED = "LENDING_CREATED";
    String LENDING_RETURNED = "LENDING_RETURNED";
    String LENDING_LOST = "LENDING_LOST";
}
