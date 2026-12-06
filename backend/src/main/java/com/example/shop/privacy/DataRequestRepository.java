package com.example.shop.privacy;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DataRequestRepository extends JpaRepository<DataRequest, UUID> {
    List<DataRequest> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
