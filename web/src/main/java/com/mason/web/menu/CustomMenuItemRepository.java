package com.mason.web.menu;

import java.util.List;

import com.mason.web.menu.entity.CustomMenuItem;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomMenuItemRepository extends JpaRepository<CustomMenuItem, Long> {

    List<CustomMenuItem> findAllByOrderBySortOrderAsc();

    List<CustomMenuItem> findAllByEnabledTrueOrderBySortOrderAsc();
}