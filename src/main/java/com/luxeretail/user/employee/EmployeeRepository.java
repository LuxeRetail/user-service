package com.luxeretail.user.employee;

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
public class EmployeeRepository {

    private final DynamoDbTable<Employee> table;

    public EmployeeRepository(DynamoDbEnhancedClient enhancedClient, DynamoDbProperties properties) {
        this.table = enhancedClient.table(
                properties.tableName(Employee.TABLE_NAME),
                TableSchema.fromBean(Employee.class)
        );
    }

    public DynamoDbTable<Employee> getTable() {
        return table;
    }

    public Employee save(Employee employee) {
        table.putItem(employee);
        return employee;
    }

    public Optional<Employee> findById(String employeeId) {
        return Optional.ofNullable(table.getItem(request -> request.key(Key.builder().partitionValue(employeeId).build()).consistentRead(true)));
    }

    public void delete(String employeeId) {
        table.deleteItem(Key.builder().partitionValue(employeeId).build());
    }

    public List<Employee> findAll() {
        List<Employee> results = new ArrayList<>();
        table.scan().items().forEach(results::add);
        return results;
    }
}
