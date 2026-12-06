package com.example.shop.user;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.shop.common.security.CurrentUserId;
import com.example.shop.payment.CardService;
import com.example.shop.payment.CardService.SetupIntentResponse;
import com.example.shop.payment.PaymentGateway.SavedCard;
import com.example.shop.user.ProfileService.PasswordRequest;
import com.example.shop.user.ProfileService.ProfileRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class MeController {
    private final ProfileService profileService;
    private final CardService cardService;

    @GetMapping
    public UserResponse me(@CurrentUserId UUID userId) {
        return profileService.get(userId);
    }

    @PatchMapping
    public UserResponse update(@CurrentUserId UUID userId, @Valid @RequestBody ProfileRequest request) {
        return profileService.update(userId, request);
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@CurrentUserId UUID userId, @Valid @RequestBody PasswordRequest request) {
        profileService.changePassword(userId, request);
    }

    @PutMapping("/avatar")
    public UserResponse avatar(@CurrentUserId UUID userId, @RequestParam("file") MultipartFile file) {
        return profileService.setAvatar(userId, file);
    }

    @GetMapping("/cards")
    public List<SavedCard> cards(@CurrentUserId UUID userId) {
        return cardService.list(userId);
    }

    @PostMapping("/cards/setup-intent")
    public SetupIntentResponse setupIntent(@CurrentUserId UUID userId) {
        return cardService.setupIntent(userId);
    }

    @DeleteMapping("/cards/{paymentMethodId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void detachCard(@CurrentUserId UUID userId, @PathVariable String paymentMethodId) {
        cardService.detach(userId, paymentMethodId);
    }
}
