package com.luxeretail.user.rbac;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class RoleAssignment {

    public static final String TABLE_NAME = "role_assignments";

    private String principalKey;
    private String scopeRoleKey;
    private String roleCode;
    private String scopeType;
    private String scopeId;
    private String assignedBy;
    private String assignedAt;
    private String expiresAt;

    @DynamoDbPartitionKey
    @DynamoDbAttribute("principal_key")
    public String getPrincipalKey() {
        return principalKey;
    }

    public void setPrincipalKey(String principalKey) {
        this.principalKey = principalKey;
    }

    @DynamoDbSortKey
    @DynamoDbAttribute("scope_role_key")
    public String getScopeRoleKey() {
        return scopeRoleKey;
    }

    public void setScopeRoleKey(String scopeRoleKey) {
        this.scopeRoleKey = scopeRoleKey;
    }

    @DynamoDbAttribute("role_code")
    public String getRoleCode() {
        return roleCode;
    }

    public void setRoleCode(String roleCode) {
        this.roleCode = roleCode;
    }

    @DynamoDbAttribute("scope_type")
    public String getScopeType() {
        return scopeType;
    }

    public void setScopeType(String scopeType) {
        this.scopeType = scopeType;
    }

    @DynamoDbAttribute("scope_id")
    public String getScopeId() {
        return scopeId;
    }

    public void setScopeId(String scopeId) {
        this.scopeId = scopeId;
    }

    @DynamoDbAttribute("assigned_by")
    public String getAssignedBy() {
        return assignedBy;
    }

    public void setAssignedBy(String assignedBy) {
        this.assignedBy = assignedBy;
    }

    @DynamoDbAttribute("assigned_at")
    public String getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(String assignedAt) {
        this.assignedAt = assignedAt;
    }

    @DynamoDbAttribute("expires_at")
    public String getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(String expiresAt) {
        this.expiresAt = expiresAt;
    }
}
