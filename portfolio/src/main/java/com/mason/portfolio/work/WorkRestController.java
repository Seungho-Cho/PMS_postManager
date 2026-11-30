package com.mason.portfolio.work;

import java.util.List;

import com.mason.core.member.CurrentMemberId;
import com.mason.portfolio.common.Genre;
import com.mason.portfolio.work.dto.WorkPageResponse;
import com.mason.portfolio.work.dto.WorkRequest;
import com.mason.portfolio.work.dto.WorkResponse;
import com.mason.portfolio.work.dto.WorkSummaryResponse;
import com.mason.portfolio.work.entity.SaleStatus;
import com.mason.portfolio.work.repository.WorkSearchCondition;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 작품 API. GET /api/portfolio/works/**, /api/portfolio/modelers/{id}/works 는 비로그인 공개, /api/portfolio/me/** 는 로그인 필요.
 * 등록/수정은 multipart: "work" 파트(JSON, application/json) + "files" 파트(새 사진 파일, 0개 이상).
 */
@RestController
@RequestMapping("/api/portfolio")
public class WorkRestController {

    private final WorkService workService;

    public WorkRestController(WorkService workService) {
        this.workService = workService;
    }

    @GetMapping("/works")
    public WorkPageResponse search(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) Genre genre,
        @RequestParam(required = false) SaleStatus sale,
        @RequestParam(defaultValue = "NEWEST") String sort,
        @RequestParam(defaultValue = "0") int page
    ) {
        return workService.searchPublic(new WorkSearchCondition(keyword, genre, sale, "OLDEST".equals(sort)), page);
    }

    @GetMapping("/works/{id}")
    public WorkResponse get(@PathVariable Long id, @CurrentMemberId Long memberId) {
        return workService.get(id, memberId);
    }

    @GetMapping("/modelers/{modelerId}/works")
    public List<WorkSummaryResponse> listByModeler(@PathVariable Long modelerId, @CurrentMemberId Long memberId) {
        return workService.listByModeler(modelerId, memberId);
    }

    @PostMapping(value = "/me/works", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<WorkResponse> create(
        @CurrentMemberId Long memberId,
        @Valid @RequestPart("work") WorkRequest request,
        @RequestPart(value = "files", required = false) List<MultipartFile> files
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(workService.create(memberId, request, files));
    }

    @PutMapping(value = "/me/works/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public WorkResponse update(
        @CurrentMemberId Long memberId,
        @PathVariable Long id,
        @Valid @RequestPart("work") WorkRequest request,
        @RequestPart(value = "files", required = false) List<MultipartFile> files
    ) {
        return workService.update(memberId, id, request, files);
    }

    @DeleteMapping("/me/works/{id}")
    public ResponseEntity<Void> delete(@CurrentMemberId Long memberId, @PathVariable Long id) {
        workService.delete(memberId, id);
        return ResponseEntity.noContent().build();
    }
}
