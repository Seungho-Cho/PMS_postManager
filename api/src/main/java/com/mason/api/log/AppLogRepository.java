package com.mason.api.log;

import java.util.List;

import com.mason.api.log.entity.AppLog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AppLogRepository extends JpaRepository<AppLog, Long> {

    List<AppLog> findByTargetIdOrderByCreatedAtDesc(String targetId);
}