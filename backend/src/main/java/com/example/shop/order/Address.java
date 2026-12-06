package com.example.shop.order;

public record Address(
        String name, String line1, String line2, String city, String state, String postalCode, String country) {
}
