package com.rationtrack;
import jakarta.persistence.*;
import java.math.BigDecimal;
@Entity
public class Item {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name, unit;
    public BigDecimal monthlyQuota;
}
