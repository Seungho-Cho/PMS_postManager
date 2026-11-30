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
    { key: 'discord', label: '디스코드', locked: true },
    { key: 'x', label: 'X', type: 'text', placeholder: '@아이디' },
    { key: 'instagram', label: 'Instagram', type: 'text', placeholder: '@아이디' },
    { key: 'blog', label: '블로그', type: 'url', placeholder: 'https://blog.naver.com/…' },
    { key: 'mmz', label: 'MMZ', type: 'url', placeholder: 'mmz 내 갤러리 주소' },
    { key: 'email', label: '이메일', type: 'email', placeholder: 'name@example.com' },
    { key: 'region', label: '지역', type: 'text', placeholder: '예: 서울 마포구 (직거래·방문 가능 지역)' },
];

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

// 목록 카드에 쓰는 대표 시작가: 첫 번째 작업 유형 기준, 비공개면 '가격 문의', 전시만이면 비움
function pfRepresentativePrice(modeler) {
    if (modeler.commissionStatus === 'CLOSED') return '';
    if (!modeler.priceVisible || !modeler.priceItems.length) return '가격 문의';
    const first = modeler.priceItems[0];
    return `${first.type} ${pfPriceItemText(first)}`;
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

function pfWorkMeta(work) {
    return [work.scale, work.completedAt].filter(Boolean).join(' · ');
}

// 알약형 토글 버튼 묶음 (단일/다중 선택 공용). selected는 Set
function pfChips(labels, selected, prefix) {
    return labels.map((label) => {
        const on = selected.has(label);
        return `<button type="button" class="pf-chip" data-chip="${escapeHtml(label)}" aria-pressed="${on}">${prefix && on ? '✓ ' : ''}${escapeHtml(label)}</button>`;
    }).join('');
}

// ---------------------------------------------------------------------------
// 샘플 데이터 (백엔드 연결 전). 이름/작품명은 화면 확인용 자리표시자
// ---------------------------------------------------------------------------
const PF_SAMPLE = (() => {
    const modelers = [
        {
            id: 1, nickname: '모델러명 1', avatarUrl: null, genres: ['건프라', '디오라마'],
            visibility: 'PUBLIC', commissionStatus: 'OPEN', priceVisible: true, priceUpdatedAt: '2026.11.20',
            priceItems: [
                { type: '기본도색', mode: 'AMOUNT', amount: 50000 },
                { type: '전체완성', mode: 'W2', amount: null },
                { type: '개수 및 디테일업', mode: 'W3', amount: null },
                { type: '디오라마', mode: 'QUOTE', amount: null },
            ],
            bio: '[모델러 소개 문구 — 주력 장르, 경력, 작업 스타일 등을 회원이 직접 입력]',
            awards: [
                { year: '[연도]', contest: '[대회명]', prize: '[부문·수상 내역]' },
                { year: '[연도]', contest: '[대회명]', prize: '[부문·수상 내역]' },
            ],
            contacts: { discord: '[디스코드 ID]', x: '@[아이디]', instagram: '@[아이디]', blog: '[블로그 주소]', mmz: '[mmz 갤러리]', region: '[지역]' },
        },
        {
            id: 2, nickname: '모델러명 2', avatarUrl: null, genres: ['AFV', '디오라마'],
            visibility: 'PUBLIC', commissionStatus: 'OPEN', priceVisible: true, priceUpdatedAt: '2026.11.02',
            priceItems: [
                { type: '전체완성', mode: 'W2', amount: null },
                { type: '디오라마', mode: 'QUOTE', amount: null },
                { type: '개수 및 디테일업', mode: 'W3', amount: null },
            ],
            bio: '[모델러 소개 문구]', awards: [], contacts: { discord: '[디스코드 ID]' },
        },
        {
            id: 3, nickname: '모델러명 3', avatarUrl: null, genres: ['Figure'],
            visibility: 'PUBLIC', commissionStatus: 'PAUSED', priceVisible: false, priceUpdatedAt: '2026.10.15',
            priceItems: [{ type: '도색대행', mode: 'AMOUNT', amount: 40000 }, { type: '전체완성', mode: 'W2', amount: null }],
            bio: '[모델러 소개 문구]', awards: [], contacts: { discord: '[디스코드 ID]', instagram: '@[아이디]' },
        },
        {
            id: 4, nickname: '모델러명 4', avatarUrl: null, genres: ['건프라', 'Auto'],
            visibility: 'PUBLIC', commissionStatus: 'OPEN', priceVisible: true, priceUpdatedAt: '2026.11.11',
            priceItems: [{ type: '기본조립', mode: 'W1', amount: null }, { type: '기본도색', mode: 'AMOUNT', amount: 30000 }, { type: '수리 및 복원', mode: 'QUOTE', amount: null }],
            bio: '[모델러 소개 문구]', awards: [], contacts: { discord: '[디스코드 ID]', x: '@[아이디]' },
        },
        {
            id: 5, nickname: '모델러명 5', avatarUrl: null, genres: ['Ship', 'Aero'],
            visibility: 'PUBLIC', commissionStatus: 'CLOSED', priceVisible: false, priceUpdatedAt: null,
            priceItems: [], bio: '[모델러 소개 문구]', awards: [], contacts: { discord: '[디스코드 ID]' },
        },
        {
            id: 6, nickname: '모델러명 6', avatarUrl: null, genres: ['건프라'],
            visibility: 'PUBLIC', commissionStatus: 'OPEN', priceVisible: true, priceUpdatedAt: '2026.11.25',
            priceItems: [{ type: '디오라마', mode: 'QUOTE', amount: null }],
            bio: '[모델러 소개 문구]', awards: [], contacts: { discord: '[디스코드 ID]', email: '[이메일]' },
        },
    ];

    const works = [];
    const sales = ['ON', 'SOLD', 'NONE', 'SOLD', 'ON', 'NONE', 'SOLD', 'ON'];
    const workGenres = [['건프라'], ['AFV', '디오라마'], ['건프라'], ['건프라'], ['AFV'], ['건프라'], ['건프라'], ['디오라마']];
    let workId = 1;
    modelers.forEach((m) => {
        const count = m.id === 1 ? 8 : (m.id % 3) + 1; // 모델러별 작품 수를 다르게 해서 썸네일 1/2/3장 배치를 확인
        for (let i = 0; i < count; i++) {
            const k = (workId - 1) % sales.length;
            works.push({
                id: workId, modelerId: m.id, title: `[작품명 ${workId}]`,
                genres: m.id === 1 ? workGenres[k] : [m.genres[i % m.genres.length]],
                scale: '[스케일]', maker: '[제조사]', kitName: '[키트명]', completedAt: '[완성 연월]',
                workPeriod: i % 2 === 0 ? '[작업 기간]' : null,
                description: '[작품 설명 — 사용 도료, 기법, 작업 기간 등]',
                photos: [null, null, null, null, null], // 사진 URL (샘플은 '이미지 없음' 자리표시)
                sale: sales[k], price: k % 3 === 0 ? 150000 : null, priceHidden: false,
                visibility: workId === 2 ? 'PRIVATE' : 'PUBLIC', // 비공개 작품 예시 (목록에서 빠지는지 확인용)
            });
            workId++;
        }
    });

    const discordPosts = [
        { id: 1, title: '[글 제목 1]', tags: '#건프라', photoCount: 6 },
        { id: 2, title: '[글 제목 2]', tags: '#건프라 #도색', photoCount: 9 },
        { id: 3, title: '[글 제목 3]', tags: '#밀리터리', photoCount: 4 },
    ];

    return { modelers, works, discordPosts };
})();

// 로그인한 본인의 모델러 ID (샘플). null로 바꾸면 '모델러 정보 미등록' 흐름을 확인할 수 있다
const PF_SAMPLE_MY_MODELER_ID = 1;

const clone = (v) => JSON.parse(JSON.stringify(v));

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

// 공개 규칙: 모델러 페이지가 비공개면 그 모델러의 작품도 모두 안 보임, 작품은 각자 공개/비공개.
// TODO(백엔드): 본인에게는 자기 비공개 페이지·작품도 보여야 함 → 서버가 로그인 memberId 기준으로 판단
const isPublicModeler = (m) => m.visibility === 'PUBLIC';
const isVisibleWork = (w) => w.visibility === 'PUBLIC'
    && isPublicModeler(PF_SAMPLE.modelers.find((m) => m.id === w.modelerId));

const PortfolioApi = {
    // 최근 업데이트순, 공개 모델러만. 각 모델러에 대표작 썸네일(최대 3장)용 coverUrls 포함
    listModelers() {
        return Promise.resolve(clone(PF_SAMPLE.modelers.filter(isPublicModeler).map((m) => ({
            ...m,
            coverUrls: PF_SAMPLE.works.filter((w) => w.modelerId === m.id && isVisibleWork(w)).slice(0, 3).map((w) => w.photos[0]),
        }))));
    },
    getModeler(id) {
        const m = PF_SAMPLE.modelers.find((x) => x.id === Number(id));
        return m ? Promise.resolve(clone(m)) : Promise.reject(new Error('모델러를 찾을 수 없어요.'));
    },
    listWorks(modelerId) {
        return Promise.resolve(clone(PF_SAMPLE.works.filter((w) => w.modelerId === Number(modelerId) && isVisibleWork(w))));
    },
    // 전체 작품 (최신 등록순, 공개만). 카드에 쓰는 모델러 닉네임/프로필 사진 포함
    listAllWorks() {
        return Promise.resolve(clone(PF_SAMPLE.works.filter(isVisibleWork).reverse().map((w) => {
            const m = PF_SAMPLE.modelers.find((x) => x.id === w.modelerId);
            return { ...w, modelerNickname: m.nickname, modelerAvatarUrl: m.avatarUrl };
        })));
    },
    getWork(id) {
        const w = PF_SAMPLE.works.find((x) => x.id === Number(id));
        return w ? Promise.resolve(clone(w)) : Promise.reject(new Error('작품을 찾을 수 없어요.'));
    },
    // 로그인한 본인의 모델러 정보. 아직 등록 전이면 null
    getMyProfile() {
        return PF_SAMPLE_MY_MODELER_ID === null ? Promise.resolve(null) : this.getModeler(PF_SAMPLE_MY_MODELER_ID);
    },
    // #작품-갤러리 포럼에서 내가 쓴 글 (봇 연동 전 샘플)
    listMyDiscordPosts() {
        return Promise.resolve(clone(PF_SAMPLE.discordPosts));
    },
    // 저장 API는 아직 없음 → 화면에서 안내 문구만 띄운다
    notConnected() {
        return Promise.reject(new Error('저장 기능은 아직 서버와 연결되지 않았어요. (화면 미리보기 단계)'));
    },
};
