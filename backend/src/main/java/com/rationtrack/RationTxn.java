package com.rationtrack;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
@Entity
public class RationTxn {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne public AppUser cardholder;
    @ManyToOne public Shop shop;
    @ManyToOne public Item item;
    @ManyToOne
    @JoinColumn(name = "issued_by")
    public AppUser issuedBy;
    public BigDecimal quantity;
    public Instant createdAt = Instant.now();
}
