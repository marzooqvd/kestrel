package com.example.shop.privacy;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "data_requests")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DataRequest {
    public enum Type {
        EXPORT, DELETE
    }

    public enum Status {
        PENDING, PROCESSING, COMPLETED, FAILED
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private Type type;

    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;

    private String resultKey;
    private String error;

    @CreationTimestamp
    private Instant createdAt;

    private Instant completedAt;

    DataRequest(UUID userId, Type type) {
        this.userId = userId;
        this.type = type;
    }

    void start() {
        status = Status.PROCESSING;
    }

    void complete(String resultKey) {
        this.status = Status.COMPLETED;
        this.resultKey = resultKey;
        this.completedAt = Instant.now();
    }

    void fail(String error) {
        this.status = Status.FAILED;
        this.error = error == null ? null : error.substring(0, Math.min(error.length(), 1000));
        this.completedAt = Instant.now();
    }
}
