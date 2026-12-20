package com.abacus.scenario.application.port.out;

public interface WorkforceClient {
    String getDepartmentName(Long departmentId, String accessToken);
}
