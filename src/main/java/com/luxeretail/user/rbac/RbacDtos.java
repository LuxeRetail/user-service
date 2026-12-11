package com.luxeretail.user.rbac;

import com.luxeretail.user.customer.Customer;
import com.luxeretail.user.employee.Employee;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

public final class RbacDtos {

    private RbacDtos() {
    }

    public record CreateRoleRequest(
            @NotBlank @Size(max = 64) String roleCode,
            @NotBlank @Size(max = 120) String name,
            @Size(max = 500) String description
    ) {
    }

    public record AddPermissionRequest(
            @NotBlank @Size(max = 128) String permissionCode
    ) {
    }

    public record RoleWithPermissions(
            Role role,
            List<String> permissions
    ) {
    }

    public record LinkPrincipalRequest(
            @NotBlank String issuer,
            @NotBlank String subject,
            @NotBlank String profileType,
            @NotBlank String profileId
    ) {
    }

    public record UpdatePrincipalStatusRequest(
            @NotBlank String principalKey,
            @NotBlank String status
    ) {
    }

    public record AssignRoleRequest(
            @NotBlank String principalKey,
            @NotBlank String roleCode,
            String scopeType,
            String scopeId,
            String expiresAt
    ) {
    }

    public record MeResponse(
            String principalKey,
            String issuer,
            String subject,
            String email,
            Set<String> tokenRoles,
            AuthPrincipal principal,
            Customer customerProfile,
            Employee employeeProfile,
            List<RoleAssignment> roleAssignments,
            Set<String> permissions
    ) {
    }
}
