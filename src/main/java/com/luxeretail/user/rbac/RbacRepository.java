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

    private final DynamoDbEnhancedClient client;
    private final DynamoDbProperties properties;

    private final DynamoDbTable<AuthPrincipal> principalTable;
    private final DynamoDbIndex<AuthPrincipal> principalProfileIndex;
    private final DynamoDbTable<Role> roleTable;
    private final DynamoDbTable<RolePermission> permissionTable;
    private final DynamoDbTable<RoleAssignment> assignmentTable;
    private final DynamoDbTable<AuthorizationAudit> auditTable;

    public RbacRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbProperties properties) {
        this.client = enhancedClient;
        this.properties = properties;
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

    public Optional<AuthPrincipal> findPrincipal(String principalKey) {
        return Optional.ofNullable(principalTable.getItem(request -> request.key(Key.builder().partitionValue(principalKey).build()).consistentRead(true)));
    }

    public void onboard(com.luxeretail.user.customer.Customer customer, AuthPrincipal principal,
                        RoleAssignment assignment, AuthorizationAudit audit) {
        var customers = client.table(properties.tableName("customers"), TableSchema.fromBean(com.luxeretail.user.customer.Customer.class));
        var claims = client.table(properties.tableName("customer_email_claims"), TableSchema.fromBean(com.luxeretail.user.customer.CustomerEmailClaim.class));
        var claim = new com.luxeretail.user.customer.CustomerEmailClaim();
        claim.setEmail(customer.getContactEmail()); claim.setCustomerId(customer.getCustomerId());
        var absentPrincipal = software.amazon.awssdk.enhanced.dynamodb.Expression.builder().expression("attribute_not_exists(principal_key)").build();
        var absentEmail = software.amazon.awssdk.enhanced.dynamodb.Expression.builder().expression("attribute_not_exists(email)").build();
        client.transactWriteItems(transaction -> {
            transaction.addPutItem(customers, customer);
            transaction.addPutItem(claims, software.amazon.awssdk.enhanced.dynamodb.model.TransactPutItemEnhancedRequest
                    .builder(com.luxeretail.user.customer.CustomerEmailClaim.class).item(claim).conditionExpression(absentEmail).build());
            transaction.addPutItem(principalTable, software.amazon.awssdk.enhanced.dynamodb.model.TransactPutItemEnhancedRequest
                    .builder(AuthPrincipal.class).item(principal).conditionExpression(absentPrincipal).build());
            if (assignment != null) { transaction.addPutItem(assignmentTable, assignment); }
            transaction.addPutItem(auditTable, audit);
        });
    }

    public void savePrincipalWithAudit(AuthPrincipal principal, AuthorizationAudit audit, boolean create) {
        client.transactWriteItems(transaction -> transaction
                .addPutItem(principalTable, software.amazon.awssdk.enhanced.dynamodb.model.TransactPutItemEnhancedRequest
                        .builder(AuthPrincipal.class).item(principal).conditionExpression(
                                software.amazon.awssdk.enhanced.dynamodb.Expression.builder()
                                        .expression(create ? "attribute_not_exists(principal_key)" : "attribute_exists(principal_key)").build()).build())
                .addPutItem(auditTable, audit));
    }

    public void saveAssignmentWithAudit(RoleAssignment assignment, AuthorizationAudit audit) {
        client.transactWriteItems(transaction -> transaction.addPutItem(assignmentTable, assignment).addPutItem(auditTable, audit));
    }

    public void deleteAssignmentWithAudit(String principal, String role, AuthorizationAudit audit) {
        client.transactWriteItems(transaction -> transaction
                .addDeleteItem(assignmentTable, Key.builder().partitionValue(principal).sortValue(role).build())
                .addPutItem(auditTable, audit));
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

    public void seedRole(Role role, List<RolePermission> permissions) {
        try {
            client.transactWriteItems(transaction -> {
                transaction.addPutItem(roleTable, software.amazon.awssdk.enhanced.dynamodb.model.TransactPutItemEnhancedRequest
                        .builder(Role.class).item(role).conditionExpression(software.amazon.awssdk.enhanced.dynamodb.Expression
                                .builder().expression("attribute_not_exists(role_code)").build()).build());
                permissions.forEach(permission -> transaction.addPutItem(permissionTable, permission));
            });
        } catch (software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException failure) {
            if (failure.cancellationReasons().isEmpty() || !"ConditionalCheckFailed".equals(failure.cancellationReasons().get(0).code())
                    || failure.cancellationReasons().stream().skip(1).anyMatch(reason -> !"None".equals(reason.code()))) { throw failure; }
        }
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

    public Optional<RoleAssignment> findAssignment(String principalKey, String scopeRoleKey) {
        return Optional.ofNullable(assignmentTable.getItem(
                Key.builder().partitionValue(principalKey).sortValue(scopeRoleKey).build()
        ));
    }

    public List<RoleAssignment> findAssignmentsByPrincipal(String principalKey) {
        QueryConditional conditional = QueryConditional.keyEqualTo(Key.builder().partitionValue(principalKey).build());
        return assignmentTable.query(conditional).items().stream().toList();
    }

    public List<AuthorizationAudit> findAuditsByPrincipal(String principalKey) {
        QueryEnhancedRequest request = QueryEnhancedRequest.builder()
                .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(principalKey).build()))
                .scanIndexForward(false)
                .build();
        return auditTable.query(request).items().stream().toList();
    }
}
