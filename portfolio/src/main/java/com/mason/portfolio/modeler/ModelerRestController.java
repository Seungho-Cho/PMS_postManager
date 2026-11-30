package com.mason.portfolio.modeler;

import java.util.List;

import com.mason.core.member.CurrentMemberId;
import com.mason.portfolio.common.Genre;
import com.mason.portfolio.modeler.dto.ModelerRequest;
import com.mason.portfolio.modeler.dto.ModelerResponse;
import com.mason.portfolio.modeler.dto.ModelerSummaryResponse;
import com.mason.portfolio.modeler.entity.CommissionStatus;
import com.mason.portfolio.modeler.entity.WorkType;
import com.mason.portfolio.modeler.repository.ModelerSearchCondition;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 모델러 API. GET /api/portfolio/modelers/** 는 비로그인 공개, /api/portfolio/me/** 는 로그인 필요 (SecurityConfig).
 */
@RestController
@RequestMapping("/api/portfolio")
public class ModelerRestController {

    private final ModelerService modelerService;
    private final ModelerAvatarService modelerAvatarService;

    public ModelerRestController(ModelerService modelerService, ModelerAvatarService modelerAvatarService) {
        this.modelerService = modelerService;
        this.modelerAvatarService = modelerAvatarService;
    }

    @GetMapping("/modelers")
    public List<ModelerSummaryResponse> search(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) Genre genre,
        @RequestParam(required = false) WorkType workType,
        @RequestParam(required = false) CommissionStatus status
    ) {
        return modelerService.searchPublic(new ModelerSearchCondition(keyword, genre, workType, status));
    }

    @GetMapping("/modelers/{id}")
    public ModelerResponse get(@PathVariable Long id, @CurrentMemberId Long memberId) {
        return modelerService.get(id, memberId);
    }

    /** 내 모델러 정보. 등록 전이면 204 */
    @GetMapping("/me/modeler")
    public ResponseEntity<ModelerResponse> getMine(@CurrentMemberId Long memberId) {
        return modelerService.findMine(memberId)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/me/modeler")
    public ResponseEntity<ModelerResponse> register(@CurrentMemberId Long memberId, @Valid @RequestBody ModelerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(modelerService.register(memberId, request));
    }

    @PutMapping("/me/modeler")
    public ModelerResponse update(@CurrentMemberId Long memberId, @Valid @RequestBody ModelerRequest request) {
        return modelerService.update(memberId, request);
    }

    /** 프로필 사진 변경 (multipart "file"). 모델러 정보 등록 후에만 가능 */
    @PostMapping(value = "/me/modeler/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ModelerResponse changeAvatar(@CurrentMemberId Long memberId, @RequestParam("file") MultipartFile file) {
        modelerAvatarService.change(memberId, file);
        return modelerService.findMine(memberId).orElseThrow();
    }
}
