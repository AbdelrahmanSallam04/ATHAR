package com.nonprofit.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Admin entity extending User. It holds no operations itself: everything an admin can do
 * goes through IAdminService, behind the AdminServiceProxy that checks the caller is an admin.
 * The first admin is created at startup from db/.env (see AdminSetup); nobody can sign up as one.
 */
@Entity
@Table(name = "admins")
public class Admin extends User {

    public Admin() {
        super();
        setRole("ADMIN");
    }

    public Admin(String name, String contactInfo, String passwordHash) {
        super(name, contactInfo, passwordHash, "ADMIN");
    }
}
