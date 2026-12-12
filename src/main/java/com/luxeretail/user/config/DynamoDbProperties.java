package com.luxeretail.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.dynamodb")
public class DynamoDbProperties {

    private String region = "ap-southeast-2";
    private String endpoint = "";
    private String tablePrefix = "";
    private boolean autoCreateTables = false;
    private boolean seedDefaultRoles = false;

    public String tableName(String baseName) {
        return (tablePrefix == null || tablePrefix.isBlank()) ? baseName : tablePrefix + baseName;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }

    public void setTablePrefix(String tablePrefix) {
        this.tablePrefix = tablePrefix;
    }

    public boolean isAutoCreateTables() {
        return autoCreateTables;
    }

    public void setAutoCreateTables(boolean autoCreateTables) {
        this.autoCreateTables = autoCreateTables;
    }

    public boolean isSeedDefaultRoles() {
        return seedDefaultRoles;
    }

    public void setSeedDefaultRoles(boolean seedDefaultRoles) {
        this.seedDefaultRoles = seedDefaultRoles;
    }
}
