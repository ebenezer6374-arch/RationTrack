package com.rationtrack;
import jakarta.persistence.*;
import java.math.BigDecimal;
@Entity
public class Stock {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne public Shop shop;
    @ManyToOne public Item item;
    public BigDecimal quantity;
}
