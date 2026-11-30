package com.mason.core.member;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 로그인한 회원의 memberId(Long)를 주입한다. 비로그인이면 null.
 * 기능 모듈이 Spring Security에 의존하지 않도록 어노테이션만 core에 두고, 해석은 web 모듈의 리졸버가 한다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentMemberId {
}
