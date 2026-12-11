package com.luxeretail.user.rbac;

import com.luxeretail.user.config.DynamoDbProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbIndex;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;

@Repository
public class RbacRepository {

    private final DynamoDbTable<AuthPrincipal> principalTable;
    private final DynamoDbIndex<AuthPrincipal> principalProfileIndex;
    private final DynamoDbTable<Role> roleTable;
    private final DynamoDbTable<RolePermission> permissionTable;
    private final DynamoDbTable<RoleAssignment> assignmentTable;
    private final DynamoDbTable<AuthorizationAudit> auditTable;

    public RbacRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbProperties properties) {
        this.principalTable = enhancedClient.table(
                properties.tableName(AuthPrincipal.TABLE_NAME),
                TableSchema.fromBean(AuthPrincipal.class)
        );
        this.principalProfileIndex = principalTable.index(AuthPrincipal.GSI_PROFILE_ID);
        this.roleTable = enhancedClient.table(
                properties.tableName(Role.TABLE_NAME),
                TableSchema.fromBean(Role.class)
        );
        this.permissionTable = enhancedClient.table(
                properties.tableName(RolePermission.TABLE_NAME),
                TableSchema.fromBean(RolePermission.class)
        );
        this.assignmentTable = enhancedClient.table(
                properties.tableName(RoleAssignment.TABLE_NAME),
                TableSchema.fromBean(RoleAssignment.class)
        );
        this.auditTable = enhancedClient.table(
                properties.tableName(AuthorizationAudit.TABLE_NAME),
                TableSchema.fromBean(AuthorizationAudit.class)
        );
    }

    public DynamoDbTable<AuthPrincipal> getPrincipalTable() {
        return principalTable;
    }

    public DynamoDbTable<Role> getRoleTable() {
        return roleTable;
    }

    public DynamoDbTable<RolePermission> getPermissionTable() {
        return permissionTable;
    }

    public DynamoDbTable<RoleAssignment> getAssignmentTable() {
        return assignmentTable;
    }

    public DynamoDbTable<AuthorizationAudit> getAuditTable() {
        return auditTable;
    }

    public AuthPrincipal savePrincipal(AuthPrincipal principal) {
        principalTable.putItem(principal);
        return principal;
    }

    public Optional<AuthPrincipal> findPrincipal(String principalKey) {
        return Optional.ofNullable(principalTable.getItem(Key.builder().partitionValue(principalKey).build()));
    }

    public List<AuthPrincipal> findPrincipalsByProfileId(String profileId) {
        QueryConditional conditional = QueryConditional.keyEqualTo(Key.builder().partitionValue(profileId).build());
        return principalProfileIndex.query(conditional)
                .stream()
                .flatMap(page -> page.items().stream())
                .toList();
    }

    public Role saveRole(Role role) {
        roleTable.putItem(role);
        return role;
    }

    public Optional<Role> findRole(String roleCode) {
        return Optional.ofNullable(roleTable.getItem(Key.builder().partitionValue(roleCode).build()));
    }

    public List<Role> findAllRoles() {
        List<Role> results = new ArrayList<>();
        roleTable.scan().items().forEach(results::add);
        return results;
    }

    public RolePermission savePermission(RolePermission permission) {
        permissionTable.putItem(permission);
        return permission;
    }

    public List<RolePermission> findPermissionsByRole(String roleCode) {
        QueryConditional conditional = QueryConditional.keyEqualTo(Key.builder().partitionValue(roleCode).build());
        return permissionTable.query(conditional).items().stream().toList();
    }

    public void deletePermission(String roleCode, String permissionCode) {
        permissionTable.deleteItem(Key.builder().partitionValue(roleCode).sortValue(permissionCode).build());
    }

    public RoleAssignment saveAssignment(RoleAssignment assignment) {
        assignmentTable.putItem(assignment);
        return assignment;
    }

    public Optional<RoleAssignment> findAssignment(String principalKey, String scopeRoleKey) {
        return Optional.ofNullable(assignmentTable.getItem(
                Key.builder().partitionValue(principalKey).sortValue(scopeRoleKey).build()
        ));
    }

    public List<RoleAssignment> findAssignmentsByPrincipal(String principalKey) {
        QueryConditional conditional = QueryConditional.keyEqualTo(Key.builder().partitionValue(principalKey).build());
        return assignmentTable.query(conditional).items().stream().toList();
    }

    public void deleteAssignment(String principalKey, String scopeRoleKey) {
        assignmentTable.deleteItem(Key.builder().partitionValue(principalKey).sortValue(scopeRoleKey).build());
    }

    public AuthorizationAudit saveAudit(AuthorizationAudit audit) {
        auditTable.putItem(audit);
        return audit;
    }

    public List<AuthorizationAudit> findAuditsByPrincipal(String principalKey) {
        QueryEnhancedRequest request = QueryEnhancedRequest.builder()
                .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(principalKey).build()))
                .scanIndexForward(false)
                .build();
        return auditTable.query(request).items().stream().toList();
    }
}
