package com.mason.core.config;

import java.util.List;
import java.util.Optional;

import com.mason.core.config.entity.AppConfig;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;

/**
 * 외부 연동 키-값 설정({@link AppConfig})에 대한 조회/생성/수정/삭제를 담당한다.
 */
@Service
@Transactional(readOnly = true)
public class AppConfigService {

    private final AppConfigRepository appConfigRepository;

    public AppConfigService(AppConfigRepository appConfigRepository) {
        this.appConfigRepository = appConfigRepository;
    }

    public List<AppConfig> findAll() {
        return appConfigRepository.findAll();
    }

    public AppConfig findByKey(String key) {
        return appConfigRepository.findById(key)
            .orElseThrow(() -> new EntityNotFoundException(key));
    }

    /**
     * 없을 수도 있는 설정값 조회. 없으면 예외 대신 empty.
     * (findByKey의 예외를 호출 측에서 잡아도, 트랜잭션 안에서 던져진 순간 바깥 트랜잭션이 rollback-only로 표시되어
     *  커밋 시 UnexpectedRollbackException이 난다 → "없어도 되는" 조회는 이 메서드를 쓴다)
     */
    public Optional<String> findValue(String key) {
        return appConfigRepository.findById(key).map(AppConfig::getValue);
    }

    @Transactional
    public void create(String key, String value) {
        if (appConfigRepository.existsById(key)) {
            throw new EntityExistsException(key);
        }
        appConfigRepository.save(new AppConfig(key, value));
    }

    @Transactional
    public void updateValue(String key, String value) {
        findByKey(key).updateValue(value);
    }

    @Transactional
    public void delete(String key) {
        appConfigRepository.deleteById(key);
    }
}
