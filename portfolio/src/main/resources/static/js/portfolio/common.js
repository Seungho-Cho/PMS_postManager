// 포트폴리오 화면 공통: 상수, 렌더링 헬퍼, 데이터 접근(PortfolioApi).
// PortfolioApi는 지금 샘플 데이터를 돌려주지만 모든 함수가 Promise를 반환하므로,
// 백엔드 API가 생기면 각 함수 본문만 fetch('/api/portfolio/...')로 바꾸면 화면 코드는 그대로 쓸 수 있다.

const PF_GENRES = ['AFV', 'Aero', 'Ship', 'Auto', '건프라', 'Figure', '디오라마'];
const PF_WORK_TYPES = ['기본조립', '기본도색', '전체완성', '개수 및 디테일업', '디오라마', '도색대행', '수리 및 복원'];

// 의뢰 상태: OPEN 의뢰 받는 중 / PAUSED 잠시 마감 / CLOSED 의뢰 안 받음(전시만)
const PF_COMMISSION_STATUS = {
    OPEN: { label: '의뢰 받는 중', filterLabel: '의뢰 받는 중', icon: '●', cls: 'pf-status-open' },
    PAUSED: { label: '잠시 마감', filterLabel: '잠시 마감', icon: '◐', cls: 'pf-status-paused' },
    CLOSED: { label: '전시만', filterLabel: '의뢰 안 받음', icon: '○', cls: 'pf-status-none' },
};

// 작업별 시작가 표시 방식: AMOUNT 금액 / W1~W3 ₩ 등급 / QUOTE 상담 후 견적
const PF_PRICE_MODES = [
    { value: 'AMOUNT', label: '금액' },
    { value: 'W1', label: '₩' },
    { value: 'W2', label: '₩₩' },
    { value: 'W3', label: '₩₩₩' },
    { value: 'QUOTE', label: '상담 후 견적' },
];

const PF_CONTACT_DEFS = [
    { key: 'discord', label: '디스코드', type: 'text', placeholder: '디스코드 아이디' },
    { key: 'x', label: 'X', type: 'text', placeholder: '@아이디' },
    { key: 'instagram', label: 'Instagram', type: 'text', placeholder: '@아이디' },
    { key: 'blog', label: '블로그', type: 'url', placeholder: 'https://blog.naver.com/…' },
    { key: 'mmz', label: 'MMZ', type: 'url', placeholder: 'mmz 내 갤러리 주소' },
    { key: 'email', label: '이메일', type: 'email', placeholder: 'name@example.com' },
    { key: 'region', label: '지역', type: 'text', placeholder: '예: 서울 마포구 (직거래·방문 가능 지역)' },
];

// 작품 관련 링크: 최대 개수(서버 Work.MAX_LINKS와 같음), 주소 → 사이트 이름 (도메인 또는 그 하위 도메인)
const PF_MAX_WORK_LINKS = 10;
const PF_LINK_SITES = [
    ['mmzone.co.kr', 'MMZ'], ['blog.naver.com', '네이버 블로그'], ['tistory.com', '티스토리'],
    ['instagram.com', '인스타그램'], ['x.com', 'X'], ['twitter.com', 'X'], ['youtube.com', '유튜브'], ['youtu.be', '유튜브'],
];

function pfLinkHost(url) {
    try {
        return new URL(url).hostname.replace(/^www\./, '');
    } catch (e) {
        return url;
    }
}

function pfLinkSite(host) {
    const site = PF_LINK_SITES.find(([domain]) => host === domain || host.endsWith(`.${domain}`));
    return site ? site[1] : '링크';
}

function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text ?? '';
    return div.innerHTML;
}

function pfImg(url, alt) {
    if (!url) {
        return `<span class="pf-img-empty" role="img" aria-label="${escapeHtml(alt || '이미지 없음')}">이미지 없음</span>`;
    }
    return `<img class="pf-img" src="${escapeHtml(url)}" alt="${escapeHtml(alt || '')}" loading="lazy">`;
}

// 프로필 사진이 없으면 닉네임 첫 글자
function pfAvatar(name, url, sizeClass) {
    const cls = `pf-avatar ${sizeClass || ''}`.trim();
    if (url) {
        return `<img class="${cls}" src="${escapeHtml(url)}" alt="">`;
    }
    return `<span class="${cls}" aria-hidden="true">${escapeHtml((name || '?').charAt(0))}</span>`;
}

function pfTags(list) {
    return `<span class="pf-tags">${(list || []).map((t) => `<span class="pf-tag">${escapeHtml(t)}</span>`).join('')}</span>`;
}

function pfStatus(status) {
    const s = PF_COMMISSION_STATUS[status] || PF_COMMISSION_STATUS.CLOSED;
    return `<span class="pf-status ${s.cls}">${s.icon} ${s.label}</span>`;
}

function pfFormatWon(amount) {
    return `${Number(amount).toLocaleString('ko-KR')}원`;
}

// 작업별 시작가 한 줄의 표시 문구
function pfPriceItemText(item) {
    if (item.mode === 'AMOUNT') {
        return item.amount ? `${pfFormatWon(item.amount)}부터` : '가격 문의';
    }
    if (item.mode === 'QUOTE') {
        return '상담 후 견적';
    }
    return PF_PRICE_MODES.find((m) => m.value === item.mode)?.label ?? '';
}

// 목록 카드에 쓰는 작업 유형별 시작가: 가격 비공개면 각 항목 '가격 문의', 전시만이면 비움
function pfCardPriceItems(modeler) {
    if (modeler.commissionStatus === 'CLOSED') return [];
    return modeler.priceItems.map((p) => ({
        type: p.type,
        text: modeler.priceVisible ? pfPriceItemText(p) : '가격 문의',
    }));
}

// 작품 판매 정보: ON 판매중 / SOLD 판매완료 / NONE 표시 안 함, price 없거나 priceHidden이면 가격 비공개
function pfSale(work) {
    if (work.sale === 'NONE') return '';
    const showPrice = work.price && !work.priceHidden;
    if (work.sale === 'ON') {
        const price = showPrice
            ? `<span class="pf-price">${pfFormatWon(work.price)}</span>`
            : '<span class="pf-muted">가격 문의</span>';
        return `<span class="pf-sale"><span class="pf-sale-badge pf-sale-on">판매중</span>${price}</span>`;
    }
    const price = showPrice ? `<span class="pf-price-sold">${pfFormatWon(work.price)}</span>` : '';
    return `<span class="pf-sale"><span class="pf-sale-badge pf-sale-sold">판매완료</span>${price}</span>`;
}

// 작품 카드용 판매 줄: 판매 정보가 없으면 같은 높이의 빈 자리 (카드 높이를 맞추려고)
function pfCardSale(work) {
    return pfSale(work) || '<span class="pf-sale" aria-hidden="true"></span>';
}

function pfWorkMeta(work) {
    return [work.scale, work.completedAt].filter(Boolean).join(' · ');
}

// 모델러 카드 썸네일: 대표작 1 + 최근작 2 (작품 수에 따라 1장 / 반반 / 1+2)
function pfModelerCover(modeler) {
    const urls = modeler.coverUrls.length ? modeler.coverUrls : [null];
    const imgs = urls.map((url, i) => pfImg(url, i === 0 ? `${modeler.nickname}의 대표 작품` : '')).join('');
    return `<div class="pf-cover"><div class="pf-cover-grid pf-cover-${urls.length}">${imgs}</div></div>`;
}

// 모델러 카드의 작업 유형별 시작가 목록 (전시만이거나 등록한 유형이 없으면 생략)
function pfCardPrices(modeler) {
    const items = pfCardPriceItems(modeler);
    if (!items.length) return '';
    return `<ul class="pf-card-prices">${items.map((p) =>
        `<li><span>${escapeHtml(p.type)}</span><span>${escapeHtml(p.text)}</span></li>`).join('')}</ul>`;
}

/**
 * 목록 화면의 검색·필터 여닫기 (돋보기 버튼). 닫혀 있을 때 적용 중인 조건 수를 배지로 보여준다.
 * countActive: 적용 중인 조건 수를 돌려주는 함수. 반환값 update()를 조건이 바뀔 때마다 호출
 */
function pfSetupFilterToggle(countActive) {
    const btn = document.getElementById('filterToggle');
    const panel = document.getElementById('advFilter');
    const badge = document.getElementById('filterBadge');
    const update = () => {
        const open = !panel.hidden;
        const n = countActive();
        btn.setAttribute('aria-expanded', String(open));
        btn.setAttribute('aria-label', `검색·필터 ${open ? '닫기' : '열기'}${n ? ` (적용 ${n}개)` : ''}`);
        btn.classList.toggle('is-active', n > 0);
        badge.textContent = n;
        badge.hidden = open || n === 0;
    };
    btn.addEventListener('click', () => {
        panel.hidden = !panel.hidden;
        update();
        if (!panel.hidden) panel.querySelector('input, select')?.focus();
    });
    update();
    return update;
}

// 알약형 토글 버튼 묶음 (단일/다중 선택 공용). selected는 Set
function pfChips(labels, selected, prefix) {
    return labels.map((label) => {
        const on = selected.has(label);
        return `<button type="button" class="pf-chip" data-chip="${escapeHtml(label)}" aria-pressed="${on}">${prefix && on ? '✓ ' : ''}${escapeHtml(label)}</button>`;
    }).join('');
}

// 로그인 상태면 본인 모델러 정보(없으면 null), 비로그인이면 undefined
function pfLoadMe(loggedIn) {
    return loggedIn ? PortfolioApi.getMyProfile() : Promise.resolve(undefined);
}

// 공통 대화상자 열기/닫기 (preview-modal 재사용): 배경 클릭·Esc·[data-close]로 닫힘, 닫으면 연 버튼으로 포커스 복귀
function pfOpenDialog(dialog) {
    const opener = document.activeElement;
    const close = () => {
        dialog.hidden = true;
        document.body.classList.remove('pf-modal-open');
        dialog.removeEventListener('click', onClick);
        dialog.removeEventListener('keydown', onKey);
        opener?.focus();
    };
    const onClick = (e) => { if (e.target === dialog || e.target.closest('[data-close]')) close(); };
    const onKey = (e) => { if (e.key === 'Escape') close(); };
    dialog.addEventListener('click', onClick);
    dialog.addEventListener('keydown', onKey);
    dialog.hidden = false;
    document.body.classList.add('pf-modal-open');
    (dialog.querySelector('[data-autofocus]') || dialog.querySelector('[data-close]'))?.focus();
}

// ---------------------------------------------------------------------------
// 서버 API ↔ 화면 데이터 변환. API는 enum 코드(GUNPLA), 화면은 라벨(건프라)을 쓴다
// ---------------------------------------------------------------------------
const PF_GENRE_CODES = { AFV: 'AFV', AERO: 'Aero', SHIP: 'Ship', AUTO: 'Auto', GUNPLA: '건프라', FIGURE: 'Figure', DIORAMA: '디오라마' };
const PF_WORK_TYPE_CODES = {
    BASIC_ASSEMBLY: '기본조립', BASIC_PAINT: '기본도색', FULL_FINISH: '전체완성', DETAIL_UP: '개수 및 디테일업',
    DIORAMA: '디오라마', PAINT_SERVICE: '도색대행', REPAIR: '수리 및 복원',
};
const pfCodeOf = (map, label) => Object.keys(map).find((code) => map[code] === label);

function fromApiModeler(m) {
    const contacts = {};
    (m.contacts || []).forEach((c) => { contacts[c.type.toLowerCase()] = c.value || ''; });
    return {
        ...m,
        genres: (m.genres || []).map((g) => PF_GENRE_CODES[g] || g),
        priceItems: (m.priceItems || []).map((p) => ({ type: PF_WORK_TYPE_CODES[p.workType] || p.workType, mode: p.mode, amount: p.amount })),
        awards: m.awards || [],
        contacts,
        priceUpdatedAt: m.priceUpdatedAt ? m.priceUpdatedAt.replaceAll('-', '.') : null,
        coverUrls: m.coverUrls || [],
    };
}

/**
 * 정보 수정 화면 상태 → 등록/수정 요청 본문.
 * contacts: { discord: { on, value }, x: { on, value }, ... } 중 공개(on)인 것만 보낸다
 */
function toModelerRequest(form) {
    const contacts = {};
    Object.entries(form.contacts).forEach(([key, c]) => {
        if (c.on) contacts[key.toUpperCase()] = c.value;
    });
    return {
        nickname: form.nickname,
        bio: form.bio,
        genres: [...form.genres].map((label) => pfCodeOf(PF_GENRE_CODES, label)),
        awards: form.awards,
        contacts,
        commissionStatus: form.commissionStatus,
        priceVisible: form.priceVisible,
        priceItems: form.priceItems.map((p) => ({ workType: pfCodeOf(PF_WORK_TYPE_CODES, p.type), mode: p.mode, amount: p.amount })),
        visibility: form.visibility,
    };
}

// fetch 공통: 실패 시 서버 메시지({message})로 Error, 204면 null
async function pfFetchJson(url, options = {}) {
    let res;
    try {
        res = await fetch(url, options);
    } catch (e) {
        throw new Error('서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.');
    }
    if (res.status === 204) return null;
    const body = await res.json().catch(() => null);
    if (!res.ok) throw new Error(body?.message || `요청이 실패했어요. (${res.status})`);
    return body;
}

const PortfolioApi = {
    // 공개 모델러 목록 (서버 QueryDSL 검색, 최근 업데이트순). filters 값은 화면 라벨, '전체'/빈 값은 조건 없음
    listModelers(filters = {}) {
        const params = new URLSearchParams();
        if (filters.keyword) params.set('keyword', filters.keyword);
        const genre = pfCodeOf(PF_GENRE_CODES, filters.genre);
        if (genre) params.set('genre', genre);
        const workType = pfCodeOf(PF_WORK_TYPE_CODES, filters.workType);
        if (workType) params.set('workType', workType);
        if (filters.status && PF_COMMISSION_STATUS[filters.status]) params.set('status', filters.status);
        return pfFetchJson(`/api/portfolio/modelers?${params}`).then((list) => list.map(fromApiModeler));
    },
    getModeler(id) {
        return pfFetchJson(`/api/portfolio/modelers/${encodeURIComponent(id)}`).then(fromApiModeler);
    },
    // 로그인한 본인의 모델러 정보. 아직 등록 전이면 null
    getMyProfile() {
        return pfFetchJson('/api/portfolio/me/modeler').then((m) => (m ? fromApiModeler(m) : null));
    },
    // 등록(isNew) 또는 수정. 저장된 모델러를 돌려준다
    saveMyProfile(form, isNew) {
        return pfFetchJson('/api/portfolio/me/modeler', {
            method: isNew ? 'POST' : 'PUT',
            headers: { 'Content-Type': 'application/json', ...csrfHeader() },
            body: JSON.stringify(toModelerRequest(form)),
        }).then(fromApiModeler);
    },

    // 프로필 사진 변경 (모델러 정보 등록 후에만 가능). 서버가 400x400 정사각형으로 잘라 저장
    uploadMyAvatar(file) {
        const body = new FormData();
        body.append('file', file);
        return pfFetchJson('/api/portfolio/me/modeler/avatar', {
            method: 'POST',
            headers: { ...csrfHeader() }, // Content-Type은 브라우저가 multipart 경계값과 함께 채움
            body,
        }).then(fromApiModeler);
    },

    // ---- 작품 ----

    // 모델러 상세의 작품 목록 (최신순, 본인이면 비공개 포함)
    listWorks(modelerId) {
        return pfFetchJson(`/api/portfolio/modelers/${encodeURIComponent(modelerId)}/works`)
            .then((list) => list.map(fromApiWorkSummary));
    },
    // 전체 작품 목록 한 페이지 (24개). filters 값은 화면 라벨, '전체'면 조건 없음
    listAllWorks(filters = {}, page = 0) {
        const params = new URLSearchParams({ page: String(page), sort: filters.sort || 'NEWEST' });
        if (filters.keyword) params.set('keyword', filters.keyword);
        const genre = pfCodeOf(PF_GENRE_CODES, filters.genre);
        if (genre) params.set('genre', genre);
        if (filters.sale === 'ON' || filters.sale === 'SOLD') params.set('sale', filters.sale);
        return pfFetchJson(`/api/portfolio/works?${params}`).then((res) => ({
            works: res.content.map(fromApiWorkSummary), totalCount: res.totalCount, hasNext: res.hasNext,
        }));
    },
    getWork(id) {
        return pfFetchJson(`/api/portfolio/works/${encodeURIComponent(id)}`).then(fromApiWork);
    },
    /**
     * 작품 등록(workId 없음) / 수정. photos는 화면 순서대로 { existingId } | { file } | { remoteUrl }.
     * 새 파일은 브라우저에서 긴 변 2048px로 줄여서 보낸다 (요청 크기 제한, 서버도 리사이즈본만 저장)
     */
    async saveWork(workId, form, photos, coverIndex) {
        const body = new FormData();
        const refs = [];
        let fileIndex = 0;
        for (const p of photos) {
            if (p.existingId) {
                refs.push({ existingId: p.existingId });
            } else if (p.file) {
                body.append('files', await pfResizeForUpload(p.file), 'photo.jpg');
                refs.push({ fileIndex: fileIndex++ });
            } else {
                refs.push({ url: p.remoteUrl });
            }
        }
        const work = {
            ...form,
            genres: [...form.genres].map((label) => pfCodeOf(PF_GENRE_CODES, label)),
            photos: refs,
            coverIndex,
        };
        body.append('work', new Blob([JSON.stringify(work)], { type: 'application/json' }));
        return pfFetchJson(workId ? `/api/portfolio/me/works/${workId}` : '/api/portfolio/me/works', {
            method: workId ? 'PUT' : 'POST',
            headers: { ...csrfHeader() },
            body,
        }).then(fromApiWork);
    },
    deleteWork(workId) {
        return pfFetchJson(`/api/portfolio/me/works/${workId}`, { method: 'DELETE', headers: { ...csrfHeader() } });
    },
    // 작품 포럼에서 내가 쓴 글 최신순: [{ id(문자열), title, tags, createdAt }]
    listMyDiscordPosts() {
        return pfFetchJson('/api/portfolio/me/discord-posts');
    },
    // 내 글의 사진: { id, title, photos: [{ url(원본), thumbUrl }] }
    getMyDiscordPost(threadId) {
        return pfFetchJson(`/api/portfolio/me/discord-posts/${encodeURIComponent(threadId)}`);
    },
};

// 작품 API 응답 → 화면 형식 (장르 라벨, 판매 필드명: sale/price, 카드는 photos[0]에 대표 썸네일)
function fromApiWorkSummary(w) {
    return {
        ...w,
        genres: (w.genres || []).map((g) => PF_GENRE_CODES[g] || g),
        sale: w.saleStatus,
        price: w.salePrice,
        photos: [w.coverThumbUrl],
    };
}

function fromApiWork(w) {
    return {
        ...fromApiWorkSummary(w),
        photos: w.photos.map((p) => p.imageUrl),
        photoItems: w.photos, // 수정 화면용 { id, imageUrl, thumbUrl, cover }
        coverIndex: Math.max(0, w.photos.findIndex((p) => p.cover)),
    };
}

// 업로드 전 리사이즈: 긴 변 2048px 이하 JPEG. 이미 작으면 다시 인코딩만 (EXIF 회전은 브라우저가 반영)
async function pfResizeForUpload(file, maxSize = 2048) {
    const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
    const ratio = Math.min(1, maxSize / Math.max(bitmap.width, bitmap.height));
    const canvas = document.createElement('canvas');
    canvas.width = Math.round(bitmap.width * ratio);
    canvas.height = Math.round(bitmap.height * ratio);
    const ctx = canvas.getContext('2d');
    ctx.fillStyle = '#fff'; // PNG 투명 배경 → 흰색 (JPEG는 투명 미지원)
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    bitmap.close();
    return new Promise((resolve, reject) => canvas.toBlob(
        (blob) => (blob ? resolve(blob) : reject(new Error('사진을 처리하지 못했어요.'))), 'image/jpeg', 0.9));
}
