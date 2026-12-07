package com.example.shop.common.exception;

import java.util.function.Supplier;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

public final class UniqueIndex {
    private UniqueIndex() {
    }

    public static <T> T write(String index, Supplier<T> write, Supplier<AppException> taken) {
        try {
            return write.get();
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException violation && index.equals(violation.getConstraintName())) {
                throw taken.get();
            }
            throw e;
        }
    }
}
