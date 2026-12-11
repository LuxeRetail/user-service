package com.luxeretail.user.employee;

import com.luxeretail.user.common.ApiException;
import com.luxeretail.user.common.IdGenerator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;

    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    public Employee createEmployee(CreateEmployeeRequest req) {
        String now = IdGenerator.nowIso();
        Employee employee = new Employee();
        employee.setEmployeeId(IdGenerator.nextId("emp"));
        employee.setEmployeeNumber(req.employeeNumber().trim());
        employee.setFirstName(req.firstName().trim());
        employee.setLastName(req.lastName().trim());
        employee.setWorkEmail(req.workEmail().trim().toLowerCase());
        employee.setJobTitle(req.jobTitle());
        employee.setDepartment(req.department());
        employee.setHomeLocationId(req.homeLocationId());
        employee.setEmploymentStatus("ACTIVE");
        employee.setHiredAt(req.hiredAt() != null && !req.hiredAt().isBlank() ? req.hiredAt().trim() : now);
        employee.setUpdatedAt(now);
        return employeeRepository.save(employee);
    }

    public Employee getEmployee(String employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found: " + employeeId));
    }

    public List<Employee> listEmployees() {
        return employeeRepository.findAll();
    }

    public Employee updateEmployee(String employeeId, UpdateEmployeeRequest req) {
        Employee employee = getEmployee(employeeId);
        if (req.firstName() != null && !req.firstName().isBlank()) {
            employee.setFirstName(req.firstName().trim());
        }
        if (req.lastName() != null && !req.lastName().isBlank()) {
            employee.setLastName(req.lastName().trim());
        }
        if (req.workEmail() != null && !req.workEmail().isBlank()) {
            employee.setWorkEmail(req.workEmail().trim().toLowerCase());
        }
        if (req.jobTitle() != null) {
            employee.setJobTitle(req.jobTitle());
        }
        if (req.department() != null) {
            employee.setDepartment(req.department());
        }
        if (req.homeLocationId() != null) {
            employee.setHomeLocationId(req.homeLocationId());
        }
        if (req.employmentStatus() != null && !req.employmentStatus().isBlank()) {
            employee.setEmploymentStatus(req.employmentStatus().trim().toUpperCase());
        }
        employee.setUpdatedAt(IdGenerator.nowIso());
        return employeeRepository.save(employee);
    }

    public record CreateEmployeeRequest(
            @NotBlank @Size(max = 64) String employeeNumber,
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 255) String workEmail,
            @Size(max = 120) String jobTitle,
            @Size(max = 120) String department,
            @Size(max = 64) String homeLocationId,
            String hiredAt
    ) {
    }

    public record UpdateEmployeeRequest(
            @Size(max = 100) String firstName,
            @Size(max = 100) String lastName,
            @Email @Size(max = 255) String workEmail,
            @Size(max = 120) String jobTitle,
            @Size(max = 120) String department,
            @Size(max = 64) String homeLocationId,
            @Size(max = 32) String employmentStatus
    ) {
    }
}
