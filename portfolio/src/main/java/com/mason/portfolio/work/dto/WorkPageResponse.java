package com.mason.portfolio.work.dto;

import java.util.List;

/**
 * 전체 작품 목록 한 페이지. totalCount는 화면의 "작품 N개", hasNext는 "작품 더 보기" 버튼 표시용.
 */
public record WorkPageResponse(List<WorkSummaryResponse> content, long totalCount, boolean hasNext) {
}
