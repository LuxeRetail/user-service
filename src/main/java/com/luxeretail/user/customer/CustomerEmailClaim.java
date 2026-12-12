package com.luxeretail.user.customer;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.*;

/** A primary-key claim enforces email uniqueness; a GSI alone cannot do so. */
@DynamoDbBean
public class CustomerEmailClaim {
    private String email;
    private String customerId;
    @DynamoDbPartitionKey
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    @DynamoDbAttribute("customer_id")
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
}
