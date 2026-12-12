package com.luxeretail.user.config;

import com.luxeretail.user.common.IdGenerator;
import com.luxeretail.user.customer.Customer;
import com.luxeretail.user.customer.CustomerAddressRepository;
import com.luxeretail.user.customer.CustomerRepository;
import com.luxeretail.user.employee.EmployeeRepository;
import com.luxeretail.user.rbac.AuthPrincipal;
import com.luxeretail.user.rbac.RbacRepository;
import com.luxeretail.user.rbac.Role;
import com.luxeretail.user.rbac.RolePermission;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.model.CreateTableEnhancedRequest;
import software.amazon.awssdk.enhanced.dynamodb.model.EnhancedGlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.Projection;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ProvisionedThroughput;
import software.amazon.awssdk.services.dynamodb.model.ResourceInUseException;

@Component
public class LocalDynamoDbInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalDynamoDbInitializer.class);
    private static final ProvisionedThroughput DEFAULT_THROUGHPUT = ProvisionedThroughput.builder()
            .readCapacityUnits(5L)
            .writeCapacityUnits(5L)
            .build();

    private final DynamoDbProperties properties;
    private final CustomerRepository customerRepository;
    private final CustomerAddressRepository customerAddressRepository;
    private final EmployeeRepository employeeRepository;
    private final RbacRepository rbacRepository;

    public LocalDynamoDbInitializer(
            DynamoDbProperties properties,
            CustomerRepository customerRepository,
            CustomerAddressRepository customerAddressRepository,
            EmployeeRepository employeeRepository,
            RbacRepository rbacRepository
    ) {
        this.properties = properties;
        this.customerRepository = customerRepository;
        this.customerAddressRepository = customerAddressRepository;
        this.employeeRepository = employeeRepository;
        this.rbacRepository = rbacRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (properties.isAutoCreateTables()) {
            createTableWithGsi(customerRepository.getTable(), Customer.GSI_CONTACT_EMAIL);
            createTable(customerRepository.getEmailClaims());
            createTable(customerAddressRepository.getTable());
            createTable(employeeRepository.getTable());
            createTableWithGsi(rbacRepository.getPrincipalTable(), AuthPrincipal.GSI_PROFILE_ID);
            createTable(rbacRepository.getRoleTable());
            createTable(rbacRepository.getPermissionTable());
            createTable(rbacRepository.getAssignmentTable());
            createTable(rbacRepository.getAuditTable());
        }

        if (properties.isSeedDefaultRoles()) {
            seedRole("CUSTOMER", "Customer", "Default retail customer role",
                    List.of("profile:read", "profile:write", "address:manage", "order:create", "order:read:own"));
            seedRole("ADMIN", "Administrator", "Full administrative access across user and RBAC domains",
                    List.of("users:manage", "employees:manage", "roles:manage", "principals:manage", "audit:read"));
            seedRole("STAFF", "Operations Staff", "Internal employee role for store and inventory operations",
                    List.of("profile:read", "customers:read", "inventory:manage"));
        }
    }

    private void createTable(DynamoDbTable<?> table) {
        try {
            table.createTable(CreateTableEnhancedRequest.builder()
                    .provisionedThroughput(DEFAULT_THROUGHPUT)
                    .build());
            log.info("Created DynamoDB table: {}", table.tableName());
        } catch (ResourceInUseException ignored) {
            log.debug("DynamoDB table already exists: {}", table.tableName());
        }
    }

    private void createTableWithGsi(DynamoDbTable<?> table, String gsiName) {
        try {
            EnhancedGlobalSecondaryIndex gsi = EnhancedGlobalSecondaryIndex.builder()
                    .indexName(gsiName)
                    .projection(Projection.builder().projectionType(ProjectionType.ALL).build())
                    .provisionedThroughput(DEFAULT_THROUGHPUT)
                    .build();
            table.createTable(CreateTableEnhancedRequest.builder()
                    .provisionedThroughput(DEFAULT_THROUGHPUT)
                    .globalSecondaryIndices(gsi)
                    .build());
            log.info("Created DynamoDB table with GSI {}: {}", gsiName, table.tableName());
        } catch (ResourceInUseException ignored) {
            log.debug("DynamoDB table already exists: {}", table.tableName());
        }
    }

    private void seedRole(String code, String name, String description, List<String> permissions) {
        if (rbacRepository.findRole(code).isEmpty()) {
            String now = IdGenerator.nowIso();
            Role role = new Role();
            role.setRoleCode(code);
            role.setName(name);
            role.setDescription(description);
            role.setStatus("ACTIVE");
            role.setCreatedAt(now);
            role.setUpdatedAt(now);
            var records = new java.util.ArrayList<RolePermission>();
            for (String permission : permissions) {
                RolePermission rp = new RolePermission();
                rp.setRoleCode(code);
                rp.setPermissionCode(permission);
                rp.setCreatedAt(now);
                records.add(rp);
            }
            rbacRepository.seedRole(role, records);
            log.info("Seeded default role {} with {} permissions", code, permissions.size());
        }
    }
}
