package pt.psoft.g1.psoftg1.shared.model;

public interface UserEvents {
    String EXCHANGE = "LMS.users";
    String SEED_QUEUE = EXCHANGE + ".seed";

    String USER_CREATED = "USER_CREATED";
    String USER_UPDATED = "USER_UPDATED";
    String USER_DELETED = "USER_DELETED";
}
