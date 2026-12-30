package com.rationtrack;
import jakarta.persistence.*;
@Entity
public class Shop {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String code, name, area;
}
