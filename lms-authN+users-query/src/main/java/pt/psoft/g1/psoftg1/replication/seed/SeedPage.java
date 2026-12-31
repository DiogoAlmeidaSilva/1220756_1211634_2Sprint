package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;

import java.util.List;

/**
 * Page of users sent by lms-authN+users-command
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SeedPage(List<UserViewAMQP> users, boolean last) {
}
