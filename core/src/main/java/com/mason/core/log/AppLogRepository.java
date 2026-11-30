package com.mason.core.log;

import java.util.List;

import com.mason.core.log.entity.AppLog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AppLogRepository extends JpaRepository<AppLog, Long> {

    List<AppLog> findByTargetIdOrderByCreatedAtDesc(String targetId);
}