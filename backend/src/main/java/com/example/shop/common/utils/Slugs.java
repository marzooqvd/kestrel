package com.example.shop.common.utils;

import java.text.Normalizer;
import java.util.Locale;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;

public final class Slugs {
    private Slugs() {
    }

    /** The explicit slug when given, else one derived from the name; both are normalized to a-z, 0-9 and dashes. */
    public static String of(String slug, String name) {
        String source = slug == null || slug.isBlank() ? name : slug;
        String result = Normalizer.normalize(source, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (result.isEmpty()) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        return result;
    }
}
