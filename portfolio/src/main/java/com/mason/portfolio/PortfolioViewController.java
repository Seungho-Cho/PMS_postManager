package com.mason.portfolio;

import com.mason.core.config.AppConfigService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 회원 포트폴리오 화면. 목록/모델러 상세/작품 상세는 비로그인 공개, /portfolio/me/** 는 로그인 필요(SecurityConfig).
 * 화면 데이터는 각 페이지 JS가 /api/portfolio/** 를 호출해 채운다.
 */
@Controller
public class PortfolioViewController {

    /** 메이슨 오픈카톡(운영진 상담 창구) 주소. 관리자 설정 화면에서 바꾸면 재배포 없이 반영 */
    private static final String OPEN_CHAT_URL_CONFIG = "web.kakaotalk.url";

    private final AppConfigService appConfigService;

    public PortfolioViewController(AppConfigService appConfigService) {
        this.appConfigService = appConfigService;
    }

    @GetMapping("/portfolio")
    public String modelers() {
        return "portfolio/modelers";
    }

    @GetMapping("/portfolio/modelers/{id}")
    public String modelerDetail(@PathVariable Long id, Model model) {
        model.addAttribute("modelerId", id);
        // 설정이 없으면 null → 상담 버튼을 숨긴다 (findByKey는 예외로 트랜잭션을 오염시킬 수 있어 findValue 사용)
        model.addAttribute("openChatUrl", appConfigService.findValue(OPEN_CHAT_URL_CONFIG).orElse(null));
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
