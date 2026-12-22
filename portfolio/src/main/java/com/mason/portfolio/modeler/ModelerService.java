package com.mason.portfolio.modeler;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.mason.core.member.MemberService;
import com.mason.core.member.entity.Member;
import com.mason.portfolio.common.ImageUrls;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.modeler.dto.ModelerRequest;
import com.mason.portfolio.modeler.dto.ModelerResponse;
import com.mason.portfolio.modeler.dto.ModelerSummaryResponse;
import com.mason.portfolio.modeler.entity.ContactType;
import com.mason.portfolio.modeler.entity.Modeler;
import com.mason.portfolio.modeler.entity.WorkType;
import com.mason.portfolio.modeler.repository.ModelerRepository;
import com.mason.portfolio.modeler.repository.ModelerSearchCondition;
import com.mason.portfolio.work.entity.Work;
import com.mason.portfolio.work.repository.WorkRepository;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ModelerService {

    private static final String NOT_FOUND_MESSAGE = "모델러를 찾을 수 없어요.";

    private static final int COVER_COUNT = 3;

    private final ModelerRepository modelerRepository;
    private final WorkRepository workRepository;
    private final MemberService memberService;
    private final ImageUrls imageUrls;

    public ModelerService(
        ModelerRepository modelerRepository,
        WorkRepository workRepository,
        MemberService memberService,
        ImageUrls imageUrls
    ) {
        this.modelerRepository = modelerRepository;
        this.workRepository = workRepository;
        this.memberService = memberService;
        this.imageUrls = imageUrls;
    }

    /**
     * 공개 모델러 목록. 카드 썸네일은 완성 연월이 최신인 공개 작품 3개의 대표 사진 (첫 장 = 가장 최신 작품이 대표작, 대표작 지정 기능은 보류).
     */
    public List<ModelerSummaryResponse> searchPublic(ModelerSearchCondition condition) {
        List<Modeler> modelers = modelerRepository.searchPublic(condition);
        if (modelers.isEmpty()) {
            return List.of();
        }
        Map<Long, List<String>> coverKeys = new HashMap<>();
        workRepository.findByModelerIdInAndVisibilityOrderByCreatedAtDesc(
                modelers.stream().map(Modeler::getId).toList(), Visibility.PUBLIC)
            .stream().sorted(Work.COMPLETED_DESC) // 완성 연월 최신순(없으면 뒤). 모델러별 상위 3개만 쓰므로 전체 정렬이면 충분
            .forEach(w -> {
                List<String> keys = coverKeys.computeIfAbsent(w.getModeler().getId(), id -> new ArrayList<>());
                if (keys.size() < COVER_COUNT && w.getCoverPhoto() != null) {
                    keys.add(w.getCoverPhoto().getThumbKey());
                }
            });
        String baseUrl = imageUrls.baseUrl();
        return modelers.stream()
            .map(m -> ModelerSummaryResponse.of(
                m,
                ImageUrls.of(baseUrl, m.getAvatarKey()),
                coverKeys.getOrDefault(m.getId(), List.of()).stream().map(k -> ImageUrls.of(baseUrl, k)).toList()))
            .toList();
    }

    /**
     * 모델러 상세. 비공개 페이지는 본인에게만 보이고, 다른 사람에게는 존재하지 않는 것처럼 404.
     */
    public ModelerResponse get(Long modelerId, Long viewerMemberId) {
        Modeler modeler = modelerRepository.findById(modelerId)
            .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        boolean mine = viewerMemberId != null && modeler.isOwnedBy(viewerMemberId);
        if (modeler.getVisibility() == Visibility.PRIVATE && !mine) {
            throw new EntityNotFoundException(NOT_FOUND_MESSAGE);
        }
        return toResponse(modeler, mine);
    }

    /** 로그인한 본인의 모델러 정보. 아직 등록 전이면 empty */
    public Optional<ModelerResponse> findMine(Long memberId) {
        return modelerRepository.findByMemberId(memberId).map(m -> toResponse(m, true));
    }

    /** 내 모델러 정보 등록 (회원당 1개) */
    @Transactional
    public ModelerResponse register(Long memberId, ModelerRequest request) {
        if (modelerRepository.existsByMemberId(memberId)) {
            throw new EntityExistsException("이미 모델러 정보를 등록했어요.");
        }
        Modeler modeler = new Modeler(memberId, request.nickname().trim());
        apply(modeler, request);
        return toResponse(modelerRepository.save(modeler), true);
    }

    /** 내 모델러 정보 수정 (본인 것만 조회하므로 소유자 검사가 따로 필요 없음) */
    @Transactional
    public ModelerResponse update(Long memberId, ModelerRequest request) {
        Modeler modeler = modelerRepository.findByMemberId(memberId)
            .orElseThrow(() -> new EntityNotFoundException("등록된 모델러 정보가 없어요."));
        apply(modeler, request);
        return toResponse(modeler, true);
    }

    private void apply(Modeler modeler, ModelerRequest request) {
        modeler.updateBasic(request.nickname().trim(), blankToNull(request.bio()), request.genres(), request.visibility());
        modeler.replaceAwards(toAwards(request.awards()));
        modeler.replaceContacts(request.contacts() == null || request.contacts().isEmpty()
            ? Map.of() : new EnumMap<>(request.contacts()));
        modeler.updateCommission(request.commissionStatus(), request.priceVisible(), toPriceItems(request.priceItems()));
    }

    /** 대회명이 빈 행은 화면에서 추가만 하고 비워 둔 행이라 저장하지 않는다 */
    private List<Modeler.AwardValue> toAwards(List<ModelerRequest.AwardRequest> awards) {
        if (awards == null) {
            return List.of();
        }
        return awards.stream()
            .filter(a -> a.contest() != null && !a.contest().isBlank())
            .map(a -> new Modeler.AwardValue(blankToNull(a.year()), a.contest().trim(), blankToNull(a.prize())))
            .toList();
    }

    private List<Modeler.PriceItemValue> toPriceItems(List<ModelerRequest.PriceItemRequest> items) {
        if (items == null) {
            return List.of();
        }
        Set<WorkType> seen = new HashSet<>();
        for (ModelerRequest.PriceItemRequest item : items) {
            if (!seen.add(item.workType())) {
                throw new IllegalArgumentException("같은 작업 유형을 두 번 넣을 수 없어요: " + item.workType().getLabel());
            }
        }
        return items.stream().map(i -> new Modeler.PriceItemValue(i.workType(), i.mode(), i.amount())).toList();
    }

    private ModelerResponse toResponse(Modeler modeler, boolean mine) {
        // 값 없이 저장된 예전 DISCORD 행만 회원 정보로 채운다
        boolean legacyDiscord = modeler.getContacts().stream()
            .anyMatch(c -> c.getType() == ContactType.DISCORD && c.getValue() == null);
        String discordHandle = legacyDiscord
            ? memberService.findById(modeler.getMemberId()).map(ModelerService::discordHandle).orElse(null)
            : null;
        String avatarUrl = modeler.getAvatarKey() != null ? ImageUrls.of(imageUrls.baseUrl(), modeler.getAvatarKey()) : null;
        return ModelerResponse.of(modeler, avatarUrl, discordHandle, mine);
    }

    private static String discordHandle(Member member) {
        return member.getDiscordUsername() != null ? member.getDiscordUsername() : member.getGuildNickname();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
