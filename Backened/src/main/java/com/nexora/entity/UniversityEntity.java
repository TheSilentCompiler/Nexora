package com.nexora.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "universities")
public class UniversityEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "code") private String code;
    @Column(name = "name") private String name;
    @Column(name = "is_active") private boolean active;
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
}
