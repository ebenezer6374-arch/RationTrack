package com.rationtrack;
import jakarta.persistence.*;
import java.time.Instant;
@Entity
public class Complaint {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne public AppUser cardholder;
    @ManyToOne public Shop shop;
    public String subject, description, note;
    @Enumerated(EnumType.STRING) public Status status = Status.OPEN;
    public Instant createdAt = Instant.now();
    public Instant dueAt;
}
