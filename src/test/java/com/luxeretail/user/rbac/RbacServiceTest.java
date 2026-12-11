package com.luxeretail.user.rbac;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.luxeretail.user.customer.Customer;
import com.luxeretail.user.customer.CustomerService;
import com.luxeretail.user.employee.EmployeeService;
import com.luxeretail.user.security.SecurityConfig.CurrentUser;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RbacServiceTest {

    @Mock
    private RbacRepository rbacRepository;
    @Mock
    private CustomerService customerService;
    @Mock
    private EmployeeService employeeService;

    private RbacService rbacService;

    @BeforeEach
    void setUp() {
        rbacService = new RbacService(rbacRepository, customerService, employeeService);
    }

    @Test
    void assignRole_savesAssignmentAndWritesAuditLog() {
        String principalKey = "https://local.luxeretail.dev#user-1";
        AuthPrincipal principal = new AuthPrincipal();
        principal.setPrincipalKey(principalKey);

        Role role = new Role();
        role.setRoleCode("ADMIN");

        when(rbacRepository.findPrincipal(principalKey)).thenReturn(Optional.of(principal));
        when(rbacRepository.findRole("ADMIN")).thenReturn(Optional.of(role));
        when(rbacRepository.saveAssignment(any(RoleAssignment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(rbacRepository.saveAudit(any(AuthorizationAudit.class))).thenAnswer(inv -> inv.getArgument(0));

        RoleAssignment result = rbacService.assignRole(
                new RbacDtos.AssignRoleRequest(principalKey, "admin", "global", "*", null),
                "https://local.luxeretail.dev#root"
        );

        assertThat(result.getScopeRoleKey()).isEqualTo("GLOBAL#*#ADMIN");
        assertThat(result.getRoleCode()).isEqualTo("ADMIN");

        ArgumentCaptor<AuthorizationAudit> auditCaptor = ArgumentCaptor.forClass(AuthorizationAudit.class);
        verify(rbacRepository).saveAudit(auditCaptor.capture());
        assertThat(auditCaptor.getValue().getAction()).isEqualTo("ROLE_ASSIGNED");
        assertThat(auditCaptor.getValue().getRoleCode()).isEqualTo("ADMIN");
    }

    @Test
    void resolveMe_returnsLinkedCustomerProfileAndPermissions() {
        String principalKey = "https://local.luxeretail.dev#user-1";
        CurrentUser current = new CurrentUser(
                "https://local.luxeretail.dev", "user-1", principalKey, "alice@example.com", Set.of("CUSTOMER")
        );

        AuthPrincipal principal = new AuthPrincipal();
        principal.setPrincipalKey(principalKey);
        principal.setProfileType("CUSTOMER");
        principal.setProfileId("cust_1");

        Customer customer = new Customer();
        customer.setCustomerId("cust_1");
        customer.setFirstName("Alice");

        RoleAssignment assignment = new RoleAssignment();
        assignment.setPrincipalKey(principalKey);
        assignment.setRoleCode("CUSTOMER");
        assignment.setScopeRoleKey("GLOBAL#*#CUSTOMER");

        RolePermission perm = new RolePermission();
        perm.setRoleCode("CUSTOMER");
        perm.setPermissionCode("order:create");

        when(rbacRepository.findPrincipal(principalKey)).thenReturn(Optional.of(principal));
        when(customerService.getCustomer("cust_1")).thenReturn(customer);
        when(rbacRepository.findAssignmentsByPrincipal(principalKey)).thenReturn(List.of(assignment));
        when(rbacRepository.findPermissionsByRole("CUSTOMER")).thenReturn(List.of(perm));

        RbacDtos.MeResponse response = rbacService.resolveMe(current);

        assertThat(response.customerProfile()).isNotNull();
        assertThat(response.customerProfile().getFirstName()).isEqualTo("Alice");
        assertThat(response.permissions()).containsExactly("order:create");
    }
}
