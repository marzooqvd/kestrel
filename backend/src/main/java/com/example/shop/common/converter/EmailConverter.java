package com.example.shop.common.converter;

import com.example.shop.common.utils.EmailUtils;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class EmailConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String email) {
        return EmailUtils.normalize(email);
    }

    @Override
    public String convertToEntityAttribute(String dbValue) {
        return dbValue;
    }
}
