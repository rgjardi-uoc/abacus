package com.abacus.workforce.adapter.in.rest;

import com.abacus.workforce.application.port.in.EmployeeUseCase;
import com.abacus.workforce.domain.EmployeeData;
import com.abacus.workforce.domain.EmployeeStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workforce/employees")
public class EmployeeController {

    private final EmployeeUseCase employees;

    public EmployeeController(EmployeeUseCase employees) {
        this.employees = employees;
    }

    @GetMapping
    public List<EmployeeView> listEmployees(@RequestParam(required = false) String search,
                                            @RequestParam(required = false) Long departmentId,
                                            @RequestParam(required = false) EmployeeStatus status) {
        return employees.listEmployees(search, departmentId, status).stream().map(EmployeeView::from).toList();
    }

    @GetMapping("/{id}")
    public EmployeeView getEmployee(@PathVariable Long id) {
        return EmployeeView.from(employees.getEmployee(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeView createEmployee(@RequestBody EmployeeRequest request) {
        return EmployeeView.from(employees.createEmployee(request.toData()));
    }

    @PutMapping("/{id}")
    public EmployeeView updateEmployee(@PathVariable Long id, @RequestBody EmployeeRequest request) {
        return EmployeeView.from(employees.updateEmployee(id, request.toData()));
    }

    public record EmployeeRequest(String firstName, String lastName, Long departmentId, String jobTitle,
                                  BigDecimal annualGrossSalary, BigDecimal annualSalarySupplements,
                                  BigDecimal workloadPercentage, LocalDate hireDate, LocalDate terminationDate) {

        EmployeeData toData() {
            return new EmployeeData(firstName, lastName, departmentId, jobTitle, annualGrossSalary,
                    annualSalarySupplements, workloadPercentage, hireDate, terminationDate);
        }
    }
}
