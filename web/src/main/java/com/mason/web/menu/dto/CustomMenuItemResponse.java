package com.mason.web.menu.dto;

import com.mason.web.menu.entity.CustomMenuItem;
import com.mason.web.menu.entity.CustomMenuItem.MenuItemType;

public record CustomMenuItemResponse(
    Long id,
    String label,
    MenuItemType type,
    String value,
    Integer sortOrder,
    boolean enabled
) {
    public static CustomMenuItemResponse from(CustomMenuItem item) {
        return new CustomMenuItemResponse(
            item.getId(),
            item.getLabel(),
            item.getType(),
            item.getValue(),
            item.getSortOrder(),
            item.isEnabled()
        );
    }
}