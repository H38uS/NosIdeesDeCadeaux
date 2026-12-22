package com.mosioj.ideescadeaux.core.model.entities;

import java.util.Objects;

public class UserRole {

    public enum RoleName { ROLE_USER, ROLE_ADMIN, ROLE_MANAGER }

    public int id;
    public User user;       // jointure sur email
    public RoleName role;

    public UserRole() {}

    public UserRole(User user, RoleName role) {
        this.user = user;
        this.role = role;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UserRole other = (UserRole) o;
        return id == other.id || (Objects.equals(user, other.user) && role == other.role);
    }

    @Override
    public int hashCode() { return Objects.hash(user, role); }
}