package studio.quedena.gqgate.starter.roles;

import studio.quedena.gqgate.starter.model.*;
import java.util.List;
import java.util.Optional;

/** Application IAM adapter. Business rules and naturally idempotent mutations belong here. */
public interface GQGateRoleDirectory {
    /** Search text may be null; pagination is validated by the starter. */
    GQGatePage<GQGateUser> searchUsers(GQGateQuery query);
    List<GQGateRole> roles();
    /** Empty means the user does not exist, not that the user has no roles. */
    Optional<List<GQGateRole>> rolesOf(String userId);
    /** Return whether state changed; throw GQGateNotFoundException or GQGateConflictException for domain failures. */
    boolean assign(String userId, String roleId, GQGateOperator operator);
    /** Return whether state changed; throw GQGateNotFoundException or GQGateConflictException for domain failures. */
    boolean remove(String userId, String roleId, GQGateOperator operator);
}
