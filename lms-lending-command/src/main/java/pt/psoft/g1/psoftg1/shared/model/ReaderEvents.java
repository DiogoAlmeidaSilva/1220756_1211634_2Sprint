package pt.psoft.g1.psoftg1.shared.model;

/**
 * Events expected from lms-reader.
 */
public interface ReaderEvents {
    String EXCHANGE = "LMS.readers";
    String SEED_QUEUE = "LMS.readers.seed";

    String READER_CREATED = "READER_CREATED";
    String READER_UPDATED = "READER_UPDATED";
}
