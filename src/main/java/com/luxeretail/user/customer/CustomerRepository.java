package com.luxeretail.user.customer;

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

@Repository
public class CustomerRepository {

    private final DynamoDbTable<Customer> table;
    private final DynamoDbIndex<Customer> emailIndex;

    public CustomerRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbProperties properties) {
        this.table = enhancedClient.table(
                properties.tableName(Customer.TABLE_NAME),
                TableSchema.fromBean(Customer.class)
        );
        this.emailIndex = table.index(Customer.GSI_CONTACT_EMAIL);
    }

    public DynamoDbTable<Customer> getTable() {
        return table;
    }

    public Customer save(Customer customer) {
        table.putItem(customer);
        return customer;
    }

    public Optional<Customer> findById(String customerId) {
        return Optional.ofNullable(table.getItem(Key.builder().partitionValue(customerId).build()));
    }

    public Optional<Customer> findByContactEmail(String contactEmail) {
        QueryConditional conditional = QueryConditional.keyEqualTo(
                Key.builder().partitionValue(contactEmail).build()
        );
        return emailIndex.query(r -> r.queryConditional(conditional).limit(1))
                .stream()
                .flatMap(page -> page.items().stream())
                .findFirst();
    }

    public List<Customer> findAll() {
        List<Customer> results = new ArrayList<>();
        table.scan().items().forEach(results::add);
        return results;
    }

    public void deleteById(String customerId) {
        table.deleteItem(Key.builder().partitionValue(customerId).build());
    }
}
