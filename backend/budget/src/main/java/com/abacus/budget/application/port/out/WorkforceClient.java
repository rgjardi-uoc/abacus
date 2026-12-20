package com.abacus.budget.application.port.out;

import com.abacus.budget.domain.BudgetLine;
import java.util.List;

public interface WorkforceClient {

    List<BudgetLine> getEmployees(String accessToken);
}
