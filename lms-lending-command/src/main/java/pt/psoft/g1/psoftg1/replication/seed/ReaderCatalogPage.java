package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;

import java.util.List;

/**
 * Answer of lms-reader to a seed request.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReaderCatalogPage(List<ReaderViewAMQP> readers, boolean last) {
}
