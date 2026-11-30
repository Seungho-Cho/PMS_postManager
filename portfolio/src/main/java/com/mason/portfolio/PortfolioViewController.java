package com.mason.portfolio;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 회원 포트폴리오 화면. 목록/모델러 상세/작품 상세는 비로그인 공개, /portfolio/me/** 는 로그인 필요(SecurityConfig).
 * 데이터는 아직 static/js/portfolio/common.js의 샘플 데이터를 쓰고, 엔티티/API는 다음 단계에서 붙인다.
 */
@Controller
public class PortfolioViewController {

    @GetMapping("/portfolio")
    public String modelers() {
        return "portfolio/modelers";
    }

    @GetMapping("/portfolio/modelers/{id}")
    public String modelerDetail(@PathVariable Long id, Model model) {
        model.addAttribute("modelerId", id);
        return "portfolio/modeler-detail";
    }

    @GetMapping("/portfolio/works")
    public String works() {
        return "portfolio/works";
    }

    @GetMapping("/portfolio/works/{id}")
    public String workDetail(@PathVariable Long id, Model model) {
        model.addAttribute("workId", id);
        return "portfolio/work-detail";
    }

    @GetMapping("/portfolio/me/edit")
    public String profileEdit() {
        return "portfolio/profile-edit";
    }

    @GetMapping("/portfolio/me/works/new")
    public String workNew() {
        return "portfolio/work-new";
    }

    /** 작품 수정: 등록 화면을 수정 모드로 재사용 (본인 작품인지는 API가 검사) */
    @GetMapping("/portfolio/me/works/{id}/edit")
    public String workEdit(@PathVariable Long id, Model model) {
        model.addAttribute("workId", id);
        return "portfolio/work-new";
    }
}
