package com.abacus.workforce.application.port.in;

import com.abacus.workforce.application.DepartmentDetails;
import java.util.List;

public interface DepartmentUseCase {

    List<DepartmentDetails> listDepartments();

    DepartmentDetails getDepartment(Long id);

    DepartmentDetails createDepartment(String code, String name);

    DepartmentDetails updateDepartment(Long id, String code, String name, boolean active);
}
