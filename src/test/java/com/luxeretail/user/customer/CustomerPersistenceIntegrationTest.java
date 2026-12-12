package com.luxeretail.user.customer;

import com.luxeretail.user.config.DynamoDbProperties;
import java.net.URI;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import static org.junit.jupiter.api.Assertions.*;

/** Uses real migrated DynamoDB tables; no mocked persistence. */
@EnabledIfEnvironmentVariable(named = "LUXE_DYNAMO_TEST_ENDPOINT", matches = ".+")
class CustomerPersistenceIntegrationTest {
    @Test void conflictingDefaultAddressRollsBackBothWritesAndEmailClaimsAreUnique() throws Exception {
        var settings = new DynamoDbProperties();
        settings.setTablePrefix(System.getenv("LUXE_DYNAMO_TEST_PREFIX"));
        try (var client = DynamoDbClient.builder().endpointOverride(URI.create(System.getenv("LUXE_DYNAMO_TEST_ENDPOINT")))
                .region(Region.US_EAST_1).credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("local", "local"))).build()) {
            var enhanced = DynamoDbEnhancedClient.builder().dynamoDbClient(client).build();
            var customers = new CustomerRepository(enhanced, settings);
            var addresses = new CustomerAddressRepository(enhanced, settings, customers);
            var original = customer("original-" + UUID.randomUUID(), "original-" + UUID.randomUUID() + "@example.test");
            customers.save(original);
            var stale = customers.findById(original.getCustomerId()).orElseThrow();
            var newer = customers.findById(original.getCustomerId()).orElseThrow();
            newer.setFirstName("Newer"); customers.save(newer);
            var address = new CustomerAddress();
            address.setCustomerId(original.getCustomerId()); address.setAddressId("address-1");
            address.setLine1("Test address");
            stale.setDefaultShippingAddressId(address.getAddressId());
            assertThrows(TransactionCanceledException.class, () -> addresses.saveWithCustomer(address, stale));
            assertTrue(addresses.findById(original.getCustomerId(), address.getAddressId()).isEmpty());
            var current = customers.findById(original.getCustomerId()).orElseThrow();
            assertEquals("Newer", current.getFirstName()); assertNull(current.getDefaultShippingAddressId());
            current.setDefaultShippingAddressId(address.getAddressId());
            addresses.saveWithCustomer(address, current);
            assertTrue(addresses.findById(original.getCustomerId(), address.getAddressId()).isPresent());

            var changedEmail = customers.findById(original.getCustomerId()).orElseThrow();
            String previousEmail = changedEmail.getContactEmail();
            changedEmail.setContactEmail("changed-" + UUID.randomUUID() + "@example.test");
            customers.save(changedEmail);
            assertTrue(customers.findByContactEmail(previousEmail).isEmpty());
            assertEquals(original.getCustomerId(), customers.findByContactEmail(changedEmail.getContactEmail()).orElseThrow().getCustomerId());
            assertEquals(address.getAddressId(), customers.findById(original.getCustomerId()).orElseThrow().getDefaultShippingAddressId());
            // A stale delete cannot delete the address if the customer version changed.
            assertThrows(TransactionCanceledException.class, () -> addresses.deleteWithCustomer(original.getCustomerId(), address.getAddressId(), stale));
            assertTrue(addresses.findById(original.getCustomerId(), address.getAddressId()).isPresent());

            String email = "race-" + UUID.randomUUID() + "@example.test";
            var start = new CountDownLatch(1);
            var executor = Executors.newFixedThreadPool(2);
            try {
                Callable<Boolean> operation = () -> {
                    start.await();
                    try { customers.save(customer("race-" + UUID.randomUUID(), email)); return true; }
                    catch (TransactionCanceledException conflict) { return false; }
                };
                var first = executor.submit(operation); var second = executor.submit(operation); start.countDown();
                assertNotEquals(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
                assertEquals(1, customers.findAll().stream().filter(row -> email.equals(row.getContactEmail())).count());
            } finally { executor.shutdownNow(); }

            var rbac = new com.luxeretail.user.rbac.RbacRepository(enhanced, settings);
            var seededRole = new com.luxeretail.user.rbac.Role();
            seededRole.setRoleCode("SEED_" + UUID.randomUUID());
            var permission = new com.luxeretail.user.rbac.RolePermission();
            permission.setRoleCode(seededRole.getRoleCode()); permission.setPermissionCode("test:read");
            rbac.seedRole(seededRole, java.util.List.of(permission));
            assertEquals(1, rbac.findPermissionsByRole(seededRole.getRoleCode()).size());
            rbac.seedRole(seededRole, java.util.List.of());
            assertEquals(1, rbac.findPermissionsByRole(seededRole.getRoleCode()).size());
            var principal = new com.luxeretail.user.rbac.AuthPrincipal();
            principal.setPrincipalKey("test-issuer#" + UUID.randomUUID()); principal.setProfileType("CUSTOMER");
            principal.setStatus("ACTIVE");
            var onboarded = customer("onboard-" + UUID.randomUUID(), "onboard-" + UUID.randomUUID() + "@example.test");
            principal.setProfileId(onboarded.getCustomerId());
            var audit = new com.luxeretail.user.rbac.AuthorizationAudit();
            audit.setPrincipalKey(principal.getPrincipalKey()); audit.setTimestampEventKey("1#" + UUID.randomUUID());
            rbac.onboard(onboarded, principal, null, audit);
            assertTrue(rbac.findPrincipal(principal.getPrincipalKey()).isPresent());
            assertEquals(1, rbac.findAuditsByPrincipal(principal.getPrincipalKey()).size());
            var loser = customer("loser-" + UUID.randomUUID(), "loser-" + UUID.randomUUID() + "@example.test");
            audit.setTimestampEventKey("2#" + UUID.randomUUID());
            assertThrows(TransactionCanceledException.class, () -> rbac.onboard(loser, principal, null, audit));
            assertTrue(customers.findById(loser.getCustomerId()).isEmpty());
            assertTrue(customers.findByContactEmail(loser.getContactEmail()).isEmpty());
            assertEquals(1, rbac.findAuditsByPrincipal(principal.getPrincipalKey()).size());
        }
    }

    private Customer customer(String id, String email) {
        var customer = new Customer(); customer.setCustomerId(id); customer.setContactEmail(email);
        customer.setFirstName("Test"); customer.setLastName("Integration"); customer.setStatus("ACTIVE");
        return customer;
    }
}
