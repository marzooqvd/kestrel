package com.example.shop.user;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.common.security.CurrentUserId;
import com.example.shop.common.web.PageResponse;
import com.example.shop.user.AdminUserService.CreateUserRequest;
import com.example.shop.user.AdminUserService.UpdateUserRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserController {
    private final AdminUserService adminUserService;

    @GetMapping
    public PageResponse<UserResponse> users(@RequestParam(required = false) String q,
            @RequestParam(required = false) UserRole role, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return adminUserService.list(q, role, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return adminUserService.create(request);
    }

    @PatchMapping("/{id}")
    public UserResponse update(@CurrentUserId UUID adminId, @PathVariable UUID id, @RequestBody UpdateUserRequest request) {
        return adminUserService.update(adminId, id, request);
    }
}
