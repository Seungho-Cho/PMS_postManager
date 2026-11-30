package com.mason.core.config;

import com.mason.core.config.entity.AppConfig;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AppConfigRepository extends JpaRepository<AppConfig, String> {
}