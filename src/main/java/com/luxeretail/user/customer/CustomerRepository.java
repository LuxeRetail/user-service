package com.luxeretail.user.customer;

import com.luxeretail.user.config.DynamoDbProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Repository
public class CustomerRepository {

    private final DynamoDbTable<Customer> table;
    private final DynamoDbEnhancedClient client;
    private final DynamoDbTable<CustomerEmailClaim> emailClaims;
    private final DynamoDbTable<CustomerAddress> addresses;

    public CustomerRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbProperties properties) {
        this.client = enhancedClient;
        this.addresses = enhancedClient.table(properties.tableName(CustomerAddress.TABLE_NAME), TableSchema.fromBean(CustomerAddress.class));
        this.emailClaims = enhancedClient.table(properties.tableName("customer_email_claims"), TableSchema.fromBean(CustomerEmailClaim.class));
        this.table = enhancedClient.table(
                properties.tableName(Customer.TABLE_NAME),
                TableSchema.fromBean(Customer.class)
        );
    }

    public DynamoDbTable<Customer> getTable() {
        return table;
    }

    public Customer save(Customer customer) {
        var previous = findById(customer.getCustomerId());
        var claim = new CustomerEmailClaim();
        claim.setEmail(customer.getContactEmail());
        claim.setCustomerId(customer.getCustomerId());
        var condition = software.amazon.awssdk.enhanced.dynamodb.Expression.builder()
                .expression("attribute_not_exists(email) OR customer_id = :owner")
                .putExpressionValue(":owner", software.amazon.awssdk.services.dynamodb.model.AttributeValue.fromS(customer.getCustomerId())).build();
        client.transactWriteItems(transaction -> {
            transaction.addPutItem(table, customer);
            if (customer.getDefaultShippingAddressId() != null) {
                transaction.addConditionCheck(addresses, software.amazon.awssdk.enhanced.dynamodb.model.ConditionCheck.builder()
                        .key(Key.builder().partitionValue(customer.getCustomerId()).sortValue(customer.getDefaultShippingAddressId()).build())
                        .conditionExpression(software.amazon.awssdk.enhanced.dynamodb.Expression.builder()
                                .expression("attribute_exists(address_id)").build()).build());
            }
            transaction.addPutItem(emailClaims, software.amazon.awssdk.enhanced.dynamodb.model.TransactPutItemEnhancedRequest
                    .builder(CustomerEmailClaim.class).item(claim).conditionExpression(condition).build());
            previous.filter(old -> !old.getContactEmail().equals(customer.getContactEmail())).ifPresent(old ->
                    transaction.addDeleteItem(emailClaims, software.amazon.awssdk.enhanced.dynamodb.model.TransactDeleteItemEnhancedRequest
                            .builder().key(Key.builder().partitionValue(old.getContactEmail()).build())
                            .conditionExpression(software.amazon.awssdk.enhanced.dynamodb.Expression.builder()
                                    .expression("customer_id = :owner")
                                    .putExpressionValue(":owner", software.amazon.awssdk.services.dynamodb.model.AttributeValue.fromS(customer.getCustomerId())).build()).build()));
        });
        return customer;
    }

    public Optional<Customer> findById(String customerId) {
        return Optional.ofNullable(table.getItem(request -> request
                .key(Key.builder().partitionValue(customerId).build()).consistentRead(true)));
    }

    public Optional<Customer> findByContactEmail(String contactEmail) {
        var claim = emailClaims.getItem(request -> request.key(Key.builder().partitionValue(contactEmail).build()).consistentRead(true));
        if (claim != null) { return findById(claim.getCustomerId()); }
        return Optional.empty();
    }

    /** Removes the customer and frees their email address. */
    public void delete(Customer customer) {
        client.transactWriteItems(transaction -> {
            transaction.addDeleteItem(table, Key.builder().partitionValue(customer.getCustomerId()).build());
            transaction.addDeleteItem(emailClaims, Key.builder().partitionValue(customer.getContactEmail()).build());
        });
    }

    public List<Customer> findAll() {
        List<Customer> results = new ArrayList<>();
        table.scan().items().forEach(results::add);
        return results;
    }

}
