package com.experiment.requestapproval.domain;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, unique = true)
    private String username;

    protected User() {
    }

    public User(UUID id, String username) {
        this.id = id.toString();
        this.username = username;
    }

    public UUID getId() {
        return UUID.fromString(id);
    }

    public String getUsername() {
        return username;
    }
}
