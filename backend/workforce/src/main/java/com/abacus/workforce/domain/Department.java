package com.abacus.workforce.domain;

import java.util.Locale;

public record Department(Long id, String code, String name, boolean active) {

    public Department {
        code = WorkforceValidation.text("code", code == null ? null : code.strip().toUpperCase(Locale.ROOT), 20);
        name = WorkforceValidation.text("name", name, 120);
    }
}
