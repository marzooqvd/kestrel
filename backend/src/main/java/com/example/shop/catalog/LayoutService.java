package com.example.shop.catalog;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/** The global product layout, stored in settings.product_layout. */
@Service
@RequiredArgsConstructor
public class LayoutService {
    private final JdbcClient jdbc;
    private final JsonMapper jsonMapper;

    public Layout global() {
        String json = jdbc.sql("SELECT value::text FROM settings WHERE key = 'product_layout'").query(String.class).single();
        return jsonMapper.readValue(json, Layout.class);
    }

    @Transactional
    public Layout update(Layout layout) {
        jdbc.sql("UPDATE settings SET value = CAST(:value AS jsonb), updated_at = now() WHERE key = 'product_layout'")
                .param("value", jsonMapper.writeValueAsString(layout.validated()))
                .update();
        return layout;
    }
}
