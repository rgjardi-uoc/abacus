package com.abacus.workforce.adapter.in.rest;

import com.abacus.workforce.application.port.in.DepartmentUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workforce/departments")
public class DepartmentController {

    private final DepartmentUseCase departments;

    public DepartmentController(DepartmentUseCase departments) {
        this.departments = departments;
    }

    @GetMapping
    public List<DepartmentView> listDepartments() {
        return departments.listDepartments().stream().map(DepartmentView::from).toList();
    }

    @GetMapping("/{id}")
    public DepartmentView getDepartment(@PathVariable Long id) {
        return DepartmentView.from(departments.getDepartment(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentView createDepartment(@RequestBody CreateDepartmentRequest request) {
        return DepartmentView.from(departments.createDepartment(request.code(), request.name()));
    }

    @PutMapping("/{id}")
    public DepartmentView updateDepartment(@PathVariable Long id, @Valid @RequestBody UpdateDepartmentRequest request) {
        return DepartmentView.from(departments.updateDepartment(id, request.code(), request.name(), request.active()));
    }

    public record CreateDepartmentRequest(String code, String name) {
    }

    public record UpdateDepartmentRequest(String code, String name,
                                         @NotNull(message = "Active status is required.") Boolean active) {
    }
}
