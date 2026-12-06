package com.example.shop.privacy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.example.shop.storage.StorageService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DataRequestService {
    private static final Duration DOWNLOAD_TTL = Duration.ofHours(24);

    private final DataRequestRepository requests;
    private final DataRequestProcessor processor;
    private final StorageService storage;

    public record DataRequestResponse(
            UUID id, DataRequest.Type type, DataRequest.Status status, String downloadUrl, Instant createdAt,
            Instant completedAt) {
    }

    /** Not transactional on purpose: the row must be committed before the async worker looks for it. */
    public DataRequestResponse create(UUID userId, DataRequest.Type type) {
        DataRequest saved = requests.save(new DataRequest(userId, type));
        processor.process(saved.getId());
        return response(saved);
    }

    public List<DataRequestResponse> list(UUID userId) {
        return requests.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::response).toList();
    }

    private DataRequestResponse response(DataRequest r) {
        String url = r.getStatus() == DataRequest.Status.COMPLETED && r.getResultKey() != null
                ? storage.presignedUrl(r.getResultKey(), DOWNLOAD_TTL)
                : null;
        return new DataRequestResponse(r.getId(), r.getType(), r.getStatus(), url, r.getCreatedAt(), r.getCompletedAt());
    }
}
