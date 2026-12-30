package com.rationtrack;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
@Entity
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String username, fullName;
    @JsonIgnore public String passwordHash;
    @Enumerated(EnumType.STRING) public Role role;
    @ManyToOne public Shop shop;
}
