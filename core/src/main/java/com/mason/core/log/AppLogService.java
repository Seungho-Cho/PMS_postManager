package com.mason.core.log;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;

import com.mason.core.log.entity.AppLog;
import com.mason.core.log.entity.AppLog.LogSource;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외부 연동/스케줄러 실패를 {@link AppLog}로 남긴다.
 * 호출하는 트랜잭션이 실패해 롤백되더라도 로그는 남아야 해서 항상 별도 트랜잭션으로 커밋한다.
 */
@Service
public class AppLogService {

    private final AppLogRepository appLogRepository;

    public AppLogService(AppLogRepository appLogRepository) {
        this.appLogRepository = appLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(LogSource source, String targetId, String message, Throwable cause) {
        appLogRepository.save(new AppLog(source, targetId, message, stackTraceOf(cause)));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(LogSource source, String targetId, String message, String detail) {
        appLogRepository.save(new AppLog(source, targetId, message, detail));
    }

    public List<AppLog> findByTargetId(String targetId) {
        return appLogRepository.findByTargetIdOrderByCreatedAtDesc(targetId);
    }

    private String stackTraceOf(Throwable cause) {
        if (cause == null) {
            return null;
        }
        StringWriter writer = new StringWriter();
        cause.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}