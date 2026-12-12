package com.luxeretail.user.employee;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/employees")
@PreAuthorize("hasRole('ADMIN')")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Employee createEmployee(@Valid @RequestBody EmployeeService.CreateEmployeeRequest request) {
        return employeeService.createEmployee(request);
    }

    @GetMapping
    public List<Employee> listEmployees() {
        return employeeService.listEmployees();
    }

    @GetMapping("/{employeeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SERVICE') or hasAuthority('SCOPE_luxeretail-users/employees.read')")
    public Employee getEmployee(@PathVariable String employeeId) {
        return employeeService.getEmployee(employeeId);
    }

    @PatchMapping("/{employeeId}")
    public Employee updateEmployee(
            @PathVariable String employeeId,
            @Valid @RequestBody EmployeeService.UpdateEmployeeRequest request
    ) {
        return employeeService.updateEmployee(employeeId, request);
    }
}
