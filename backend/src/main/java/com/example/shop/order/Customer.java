package com.example.shop.order;

import java.util.UUID;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

@Entity
@Immutable
@Table(name = "users")
@Getter
public class Customer {
    @Id
    private UUID id;
    private String email;
    private String firstName;
    private String lastName;
}
