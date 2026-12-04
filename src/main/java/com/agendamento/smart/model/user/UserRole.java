package com.agendamento.smart.model.user;

public enum UserRole {
    ADMIN("admin"),
    USER("user"),
    SUPER_ADMIN_GLOBAL("super_admin_global");

    private String role;

    UserRole(String role) {
        this.role = role;
    }

    public String getRole() {
        return role;
    }
}
