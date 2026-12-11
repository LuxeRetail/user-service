package com.luxeretail.user.rbac;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class AuthorizationAudit {

    public static final String TABLE_NAME = "authorization_audit";

    private String principalKey;
    private String timestampEventKey;
    private String actorPrincipalKey;
    private String action;
    private String roleCode;
    private String scopeId;
    private String occurredAt;

    @DynamoDbPartitionKey
    @DynamoDbAttribute("principal_key")
    public String getPrincipalKey() {
        return principalKey;
    }

    public void setPrincipalKey(String principalKey) {
        this.principalKey = principalKey;
    }

    @DynamoDbSortKey
    @DynamoDbAttribute("timestamp_event_key")
    public String getTimestampEventKey() {
        return timestampEventKey;
    }

    public void setTimestampEventKey(String timestampEventKey) {
        this.timestampEventKey = timestampEventKey;
    }

    @DynamoDbAttribute("actor_principal_key")
    public String getActorPrincipalKey() {
        return actorPrincipalKey;
    }

    public void setActorPrincipalKey(String actorPrincipalKey) {
        this.actorPrincipalKey = actorPrincipalKey;
    }

    @DynamoDbAttribute("action")
    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    @DynamoDbAttribute("role_code")
    public String getRoleCode() {
        return roleCode;
    }

    public void setRoleCode(String roleCode) {
        this.roleCode = roleCode;
    }

    @DynamoDbAttribute("scope_id")
    public String getScopeId() {
        return scopeId;
    }

    public void setScopeId(String scopeId) {
        this.scopeId = scopeId;
    }

    @DynamoDbAttribute("occurred_at")
    public String getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(String occurredAt) {
        this.occurredAt = occurredAt;
    }
}
