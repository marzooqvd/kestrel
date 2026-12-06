package com.example.shop.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ErrorCodeTest {

    @Test
    @DisplayName("no two error codes share the same number")
    void codesAreUnique() {
        Map<Integer, List<ErrorCode>> byCode = Arrays.stream(ErrorCode.values())
                .collect(Collectors.groupingBy(ErrorCode::getCode));

        Map<Integer, List<ErrorCode>> duplicates = byCode.entrySet().stream()
                .filter(entry -> entry.getValue().size() > 1)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        assertThat(duplicates)
                .as("Duplicate error codes found: %s", duplicates)
                .isEmpty();
    }

    @ParameterizedTest(name = "{0} is a 4-digit code")
    @EnumSource(ErrorCode.class)
    void codeIsFourDigits(ErrorCode errorCode) {
        assertThat(errorCode.getCode()).isBetween(1000, 9999);
    }

    @ParameterizedTest(name = "{0} has a status and a message")
    @EnumSource(ErrorCode.class)
    void hasStatusAndMessage(ErrorCode errorCode) {
        assertThat(errorCode.getStatus()).isNotNull();
        assertThat(errorCode.getMessageTemplate()).isNotBlank();
    }

    @Test
    @DisplayName("AppException fills %s placeholders from its arguments")
    void appExceptionFormatsMessage() {
        AppException exception = new AppException(ErrorCode.RESOURCE_NOT_FOUND, "User");

        assertThat(exception.getMessage()).isEqualTo("User not found");
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }
}
