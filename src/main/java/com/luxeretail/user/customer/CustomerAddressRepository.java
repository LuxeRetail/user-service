package com.luxeretail.user.customer;

import com.luxeretail.user.config.DynamoDbProperties;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;

@Repository
public class CustomerAddressRepository {

    private final DynamoDbTable<CustomerAddress> table;
    private final DynamoDbEnhancedClient client;
    private final CustomerRepository customers;

    public CustomerAddressRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbProperties properties, CustomerRepository customers) {
        this.client = enhancedClient;
        this.customers = customers;
        this.table = enhancedClient.table(
                properties.tableName(CustomerAddress.TABLE_NAME),
                TableSchema.fromBean(CustomerAddress.class)
        );
    }

    public DynamoDbTable<CustomerAddress> getTable() {
        return table;
    }

    public CustomerAddress save(CustomerAddress address) {
        table.putItem(address);
        return address;
    }

    public void saveWithCustomer(CustomerAddress address, Customer customer) {
        client.transactWriteItems(transaction -> transaction
                .addPutItem(table, address).addPutItem(customers.getTable(), customer));
    }

    public void deleteWithCustomer(String customerId, String addressId, Customer customer) {
        client.transactWriteItems(transaction -> transaction
                .addDeleteItem(table, Key.builder().partitionValue(customerId).sortValue(addressId).build())
                .addPutItem(customers.getTable(), customer));
    }

    public Optional<CustomerAddress> findById(String customerId, String addressId) {
        Key key = Key.builder().partitionValue(customerId).sortValue(addressId).build();
        return Optional.ofNullable(table.getItem(request -> request.key(key).consistentRead(true)));
    }

    public void delete(String customerId, String addressId) {
        table.deleteItem(Key.builder().partitionValue(customerId).sortValue(addressId).build());
    }

    public List<CustomerAddress> findByCustomerId(String customerId) {
        QueryConditional conditional = QueryConditional.keyEqualTo(
                Key.builder().partitionValue(customerId).build()
        );
        return table.query(conditional).items().stream().toList();
    }

}
