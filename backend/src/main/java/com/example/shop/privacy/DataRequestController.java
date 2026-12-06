package com.example.shop.privacy;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.common.security.CurrentUserId;
import com.example.shop.privacy.DataRequestService.DataRequestResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/me/data-requests")
@RequiredArgsConstructor
public class DataRequestController {
    private final DataRequestService dataRequestService;

    public record CreateRequest(@NotNull DataRequest.Type type) {
    }

    @GetMapping
    public List<DataRequestResponse> list(@CurrentUserId UUID userId) {
        return dataRequestService.list(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public DataRequestResponse create(@CurrentUserId UUID userId, @Valid @RequestBody CreateRequest request) {
        return dataRequestService.create(userId, request.type());
    }
}
