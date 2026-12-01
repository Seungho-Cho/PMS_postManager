package com.mason.web.home;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 서비스 랜딩 페이지. 로그인 사용자 정보는 AuthModelAttributes가 공통으로 채워준다.
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "index";
    }

    /** 동호회 소개 (비로그인 공개) */
    @GetMapping("/about")
    public String about() {
        return "about";
    }

    @GetMapping("/login-required")
    public String loginRequired() {
        return "login-required";
    }
}
