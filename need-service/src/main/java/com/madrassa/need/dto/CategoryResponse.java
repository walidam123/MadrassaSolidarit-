package com.madrassa.need.dto;

import com.madrassa.need.entity.Category;

import java.util.UUID;

public record CategoryResponse(UUID id, String name, String description, boolean active) {

    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDescription(), c.isActive());
    }
}
