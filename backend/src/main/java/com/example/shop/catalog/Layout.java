package com.example.shop.catalog;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;

/** Product page layout; see "Product page layout" in docs/contract.md. Props stay a raw map so they round-trip untouched. */
public record Layout(List<Block> blocks) {
    public static final int MAX_BLOCKS = 20;
    private static final Set<String> WIDTHS = Set.of("full", "half");

    public record Block(String id, String width, String type, Map<String, Object> props) {
    }

    public Layout validated() {
        if (blocks == null || blocks.isEmpty()) {
            throw invalid("at least one block is required");
        }
        if (blocks.size() > MAX_BLOCKS) {
            throw invalid("at most " + MAX_BLOCKS + " blocks");
        }
        Set<String> ids = new HashSet<>();
        for (Block block : blocks) {
            if (block == null || block.id() == null || block.id().isBlank()) {
                throw invalid("every block needs an id");
            }
            if (!ids.add(block.id())) {
                throw invalid("duplicate block id '" + block.id() + "'");
            }
            if (!WIDTHS.contains(block.width())) {
                throw invalid("unknown width '" + block.width() + "' on block '" + block.id() + "'");
            }
            if (!propsValid(block)) {
                throw invalid("invalid props for " + block.type() + " block '" + block.id() + "'");
            }
        }
        return this;
    }

    private static boolean propsValid(Block block) {
        Map<String, Object> p = block.props() == null ? Map.of() : block.props();
        boolean titleOk = p.get("title") == null || p.get("title") instanceof String;
        return switch (block.type() == null ? "" : block.type()) {
            case "gallery" -> "carousel".equals(p.get("style")) || "grid".equals(p.get("style"));
            case "buyBox" -> p.get("showStock") instanceof Boolean && p.get("showWishlist") instanceof Boolean;
            case "description", "specs" -> titleOk;
            case "richText" -> titleOk && p.get("body") instanceof String;
            case "banner" -> p.get("text") instanceof String
                    && Set.of("info", "success", "warning", "accent").contains(p.get("tone"));
            case "related" -> titleOk && p.get("limit") instanceof Integer limit && limit >= 1 && limit <= 12;
            case "trustBadges" -> p.get("items") instanceof List<?> items && items.stream().allMatch(String.class::isInstance);
            default -> throw invalid("unknown block type '" + block.type() + "'");
        };
    }

    private static AppException invalid(String reason) {
        return new AppException(ErrorCode.INVALID_LAYOUT, reason);
    }
}
