package com.mason.portfolio.work;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.mason.portfolio.common.ImageUrls;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.modeler.entity.Modeler;
import com.mason.portfolio.modeler.repository.ModelerRepository;
import com.mason.portfolio.work.dto.WorkPageResponse;
import com.mason.portfolio.work.dto.WorkRequest;
import com.mason.portfolio.work.dto.WorkResponse;
import com.mason.portfolio.work.dto.WorkSummaryResponse;
import com.mason.portfolio.work.entity.Work;
import com.mason.portfolio.work.entity.WorkLink;
import com.mason.portfolio.work.entity.WorkPhoto;
import com.mason.portfolio.work.repository.WorkRepository;
import com.mason.portfolio.work.repository.WorkSearchCondition;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class WorkService {

    public static final int PAGE_SIZE = 24;
    private static final String NOT_FOUND_MESSAGE = "작품을 찾을 수 없어요.";

    private final WorkRepository workRepository;
    private final ModelerRepository modelerRepository;
    private final WorkPhotoStorage photoStorage;
    private final ImageUrls imageUrls;

    public WorkService(
        WorkRepository workRepository,
        ModelerRepository modelerRepository,
        WorkPhotoStorage photoStorage,
        ImageUrls imageUrls
    ) {
        this.workRepository = workRepository;
        this.modelerRepository = modelerRepository;
        this.photoStorage = photoStorage;
        this.imageUrls = imageUrls;
    }

    /** 전체 작품 목록 (공개만, 24개씩) */
    public WorkPageResponse searchPublic(WorkSearchCondition condition, int page) {
        Page<Work> result = workRepository.searchPublic(condition, PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        String baseUrl = imageUrls.baseUrl();
        return new WorkPageResponse(
            result.getContent().stream().map(w -> WorkSummaryResponse.of(w, baseUrl)).toList(),
            result.getTotalElements(),
            result.hasNext()
        );
    }

    /** 작품 상세. 다른 사람에게 보이지 않는 작품(작품 또는 모델러 페이지 비공개)은 본인 외에는 404 */
    public WorkResponse get(Long workId, Long viewerMemberId) {
        Work work = workRepository.findById(workId).orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        boolean mine = viewerMemberId != null && work.isOwnedBy(viewerMemberId);
        if (!mine && !work.isPubliclyVisible()) {
            throw new EntityNotFoundException(NOT_FOUND_MESSAGE);
        }
        return WorkResponse.of(work, imageUrls.baseUrl(), mine);
    }

    /** 모델러 상세의 작품 목록 (완성 연월 최신순). 본인은 비공개 작품도 보인다 */
    public List<WorkSummaryResponse> listByModeler(Long modelerId, Long viewerMemberId) {
        Modeler modeler = modelerRepository.findById(modelerId)
            .orElseThrow(() -> new EntityNotFoundException("모델러를 찾을 수 없어요."));
        boolean mine = viewerMemberId != null && modeler.isOwnedBy(viewerMemberId);
        if (!mine && modeler.getVisibility() == Visibility.PRIVATE) {
            throw new EntityNotFoundException("모델러를 찾을 수 없어요.");
        }
        List<Work> works = mine
            ? workRepository.findByModelerIdOrderByCreatedAtDesc(modelerId)
            : workRepository.findByModelerIdAndVisibilityOrderByCreatedAtDesc(modelerId, Visibility.PUBLIC);
        String baseUrl = imageUrls.baseUrl();
        return works.stream().sorted(Work.COMPLETED_DESC).map(w -> WorkSummaryResponse.of(w, baseUrl)).toList();
    }

    @Transactional
    public WorkResponse create(Long memberId, WorkRequest request, List<MultipartFile> files) {
        Modeler modeler = modelerRepository.findByMemberId(memberId)
            .orElseThrow(() -> new EntityNotFoundException("모델러 정보를 먼저 등록해 주세요."));
        Work work = new Work(modeler);
        work.updateInfo(toInfo(request));
        work.replaceLinks(toLinks(request.links()));
        work.replacePhotos(resolvePhotos(memberId, request, files, Map.of()), request.coverIndex());
        return WorkResponse.of(workRepository.save(work), imageUrls.baseUrl(), true);
    }

    @Transactional
    public WorkResponse update(Long memberId, Long workId, WorkRequest request, List<MultipartFile> files) {
        Work work = findMine(memberId, workId);
        work.updateInfo(toInfo(request));
        work.replaceLinks(toLinks(request.links()));
        Map<Long, WorkPhoto> existing = work.getPhotos().stream()
            .collect(Collectors.toMap(WorkPhoto::getId, Function.identity()));
        List<WorkPhoto> removed = work.replacePhotos(resolvePhotos(memberId, request, files, existing), request.coverIndex());
        photoStorage.deleteAfterCommit(removed);
        return WorkResponse.of(work, imageUrls.baseUrl(), true);
    }

    @Transactional
    public void delete(Long memberId, Long workId) {
        Work work = findMine(memberId, workId);
        photoStorage.deleteAfterCommit(List.copyOf(work.getPhotos()));
        work.getModeler().touchActivity();
        workRepository.delete(work);
    }

    /** 본인 작품만. 남의 작품이면 존재 여부를 드러내지 않도록 404 */
    private Work findMine(Long memberId, Long workId) {
        return workRepository.findById(workId)
            .filter(w -> w.isOwnedBy(memberId))
            .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
    }

    /**
     * 화면 순서대로 사진을 준비한다. 기존 사진은 그대로, 새 파일·가져오기 URL은 리사이즈 후 R2 업로드.
     * 업로드 전에 개수·대표·참조를 먼저 검증해서, 잘못된 요청 때문에 파일을 올렸다 지우는 일이 없게 한다.
     */
    private List<WorkPhoto> resolvePhotos(Long memberId, WorkRequest request, List<MultipartFile> files, Map<Long, WorkPhoto> existing) {
        List<WorkRequest.PhotoRequest> refs = request.photos();
        List<MultipartFile> uploads = files == null ? List.of() : files;
        if (request.coverIndex() < 0 || request.coverIndex() >= refs.size()) {
            throw new IllegalArgumentException("대표 사진을 골라 주세요.");
        }
        Set<Long> usedExisting = new HashSet<>();
        Set<Integer> usedFiles = new HashSet<>();
        for (WorkRequest.PhotoRequest ref : refs) {
            if (ref.existingId() != null && (!existing.containsKey(ref.existingId()) || !usedExisting.add(ref.existingId()))) {
                throw new IllegalArgumentException("이 작품의 사진이 아니거나 중복된 사진이 있어요.");
            }
            if (ref.fileIndex() != null && (ref.fileIndex() < 0 || ref.fileIndex() >= uploads.size() || !usedFiles.add(ref.fileIndex()))) {
                throw new IllegalArgumentException("사진 파일 정보가 올바르지 않아요.");
            }
            if (ref.url() != null && !ref.url().isBlank()) {
                WorkPhotoStorage.validateUrl(ref.url());
            }
        }

        List<WorkPhoto> ordered = new ArrayList<>();
        for (WorkRequest.PhotoRequest ref : refs) {
            if (ref.existingId() != null) {
                ordered.add(existing.get(ref.existingId()));
            } else if (ref.fileIndex() != null) {
                ordered.add(photoStorage.storeFile(memberId, uploads.get(ref.fileIndex())));
            } else {
                ordered.add(photoStorage.storeFromUrl(memberId, ref.url()));
            }
        }
        return ordered;
    }

    private static Work.WorkInfo toInfo(WorkRequest r) {
        return new Work.WorkInfo(
            r.title().trim(), r.genres(), trimToNull(r.scale()), trimToNull(r.maker()), trimToNull(r.kitName()),
            parseYearMonth(r.completedAt()), trimToNull(r.workPeriod()), trimToNull(r.description()),
            r.visibility(), r.saleStatus(), r.salePrice(), r.priceHidden()
        );
    }

    private static List<WorkLink> toLinks(List<WorkRequest.LinkRequest> links) {
        if (links == null) {
            return List.of();
        }
        return links.stream().map(l -> new WorkLink(l.url(), trimToNull(l.title()))).toList();
    }

    /** "2026.11" / "2026-11" / "2026.1" → YearMonth */
    static YearMonth parseYearMonth(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String[] parts = value.trim().split("[.\\-]");
        try {
            return YearMonth.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("완성 연월은 2026.11 형식으로 입력해 주세요.");
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
