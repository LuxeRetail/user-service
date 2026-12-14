package com.luxeretail.user.employee;

import com.luxeretail.user.common.ApiException;
import com.luxeretail.user.rbac.RbacRepository;
import org.springframework.stereotype.Service;

@Service
public class EmployeeRemovalService {
    private final EmployeeRepository employees;
    private final RbacRepository identities;

    public EmployeeRemovalService(EmployeeRepository employees, RbacRepository identities) {
        this.employees = employees;
        this.identities = identities;
    }

    public void remove(String employeeId) {
        if (employees.findById(employeeId).isEmpty()) {
            throw ApiException.notFound("Employee not found: " + employeeId);
        }
        if (!identities.findPrincipalsByProfileId(employeeId).isEmpty()) {
            throw ApiException.conflict("This employee has a sign-in account and cannot be deleted.");
        }
        employees.delete(employeeId);
    }
}
