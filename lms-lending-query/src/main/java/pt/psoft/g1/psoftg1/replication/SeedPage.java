package pt.psoft.g1.psoftg1.replication;

import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.ReaderViewAMQP;

import java.util.List;

/**
 * Answer of lms-lending-command to a seed request.
 */
public record SeedPage(List<ReaderViewAMQP> readers, List<LendingViewAMQP> lendings, boolean last) {
}
