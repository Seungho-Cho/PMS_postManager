package com.mason.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 기능 모듈(core, sns 등)이 com.mason.* 아래 각자 패키지에 있어서 스캔 범위를 com.mason으로 넓힌다.
 * {@link AutoConfigurationPackage}는 JPA 엔티티/리포지토리 스캔 기준 패키지를 정한다.
 */
@SpringBootApplication(scanBasePackages = "com.mason")
@AutoConfigurationPackage(basePackages = "com.mason")
@ConfigurationPropertiesScan("com.mason")
@EnableScheduling
public class WebApplication {

	public static void main(String[] args) {
		SpringApplication.run(WebApplication.class, args);
	}

}
