// 홈: 최근 공개 작품 12개 + 의뢰 받는 중인 모델러 6명을 각각 한 줄 가로 스크롤로 보여준다.
// 데이터·렌더링 헬퍼는 포트폴리오 공통(common.js의 PortfolioApi, pfImg 등)을 그대로 쓴다.
const RECENT_LIMIT = 12;
const MODELER_LIMIT = 6;
const HERO_IMAGE_LIMIT = 6;

// 사진 위 판매 배지 (판매 안 함이면 표시 없음) — 배지는 장식이라 같은 정보를 alt에도 붙인다
const HOME_SALE_BADGE = {
    ON: { label: '판매중', cls: 'pf-sale-on' },
    SOLD: { label: '판매완료', cls: 'pf-sale-sold' },
};

function renderRecentWork(w) {
    const sale = HOME_SALE_BADGE[w.sale];
    return `
        <a role="listitem" href="/portfolio/works/${w.id}" class="home-work" title="${escapeHtml(`${w.title} · ${w.modelerNickname}`)}">
            ${pfImg(w.photos[0], `${w.title} — ${w.modelerNickname}${sale ? ` (${sale.label})` : ''}`)}
            ${sale ? `<span class="home-work-badge pf-sale-badge ${sale.cls}" aria-hidden="true">${sale.label}</span>` : ''}
        </a>`;
}

// 모델러 목록 카드와 같은 구조: 작품 사진(1+2) → 프로필·이름·의뢰 상태 → 장르 → 작업 유형별 시작가(카드 맨 아래)
function renderModeler(m) {
    const prices = pfCardPrices(m);
    return `
        <a role="listitem" href="/portfolio/modelers/${m.id}" class="home-modeler">
            ${pfModelerCover(m)}
            <span class="home-modeler-body">
                <span class="home-modeler-head">
                    ${pfAvatar(m.nickname, m.avatarUrl)}
                    <span class="home-modeler-id">
                        <span class="home-modeler-name">${escapeHtml(m.nickname)}</span>
                        ${pfStatus(m.commissionStatus)}
                    </span>
                </span>
                ${pfTags(m.genres)}
                ${prices ? `<span class="home-modeler-foot">${prices}</span>` : ''}
            </span>
        </a>`;
}

// ‹ › 버튼은 보이는 폭의 80%씩 이동, 처음/끝에서는 해당 버튼과 가장자리 그라데이션을 숨긴다
function setupScroller(scroller) {
    const row = scroller.querySelector('.home-row');
    const prev = scroller.querySelector('.home-arrow-prev');
    const next = scroller.querySelector('.home-arrow-next');
    const fadePrev = scroller.querySelector('.home-fade-prev');
    const fadeNext = scroller.querySelector('.home-fade-next');
    const update = () => {
        const hasPrev = row.scrollLeft > 4;
        const hasNext = row.scrollLeft + row.clientWidth < row.scrollWidth - 4;
        prev.hidden = fadePrev.hidden = !hasPrev;
        next.hidden = fadeNext.hidden = !hasNext;
    };
    prev.addEventListener('click', () => row.scrollBy({ left: -row.clientWidth * 0.8, behavior: 'smooth' }));
    next.addEventListener('click', () => row.scrollBy({ left: row.clientWidth * 0.8, behavior: 'smooth' }));
    row.addEventListener('scroll', update, { passive: true });
    window.addEventListener('resize', update);
    return update;
}

function fillRow(rowId, emptyId, html, isEmpty) {
    const row = document.getElementById(rowId);
    row.innerHTML = html;
    row.closest('[data-scroller]').hidden = isEmpty;
    document.getElementById(emptyId).hidden = !isEmpty;
    row.closest('[data-scroller]').updateEdges();
}

function showError(rowId, emptyId, message) {
    document.getElementById(rowId).closest('[data-scroller]').hidden = true;
    const empty = document.getElementById(emptyId);
    empty.textContent = message;
    empty.hidden = false;
}

document.querySelectorAll('[data-scroller]').forEach((scroller) => {
    scroller.updateEdges = setupScroller(scroller);
});

PortfolioApi.listAllWorks({}, 0)
    .then((res) => {
        const recent = res.works.slice(0, RECENT_LIMIT);
        fillRow('recentRow', 'recentEmpty', recent.map(renderRecentWork).join(''), recent.length === 0);
        document.getElementById('workCount').textContent = res.totalCount;
        document.getElementById('heroBg').innerHTML = recent
            .map((w) => w.photos[0]).filter(Boolean).slice(0, HERO_IMAGE_LIMIT)
            .map((url) => `<img src="${escapeHtml(url)}" alt="">`).join('');
    })
    .catch((err) => showError('recentRow', 'recentEmpty', err.message));

PortfolioApi.listModelers({ status: 'OPEN' })
    .then((list) => {
        const open = list.slice(0, MODELER_LIMIT);
        fillRow('modelerRow', 'modelerEmpty', open.map(renderModeler).join(''), open.length === 0);
    })
    .catch((err) => showError('modelerRow', 'modelerEmpty', err.message));

// 공개 모델러 전체 수 (목록 API가 공개 모델러만 돌려줌)
PortfolioApi.listModelers()
    .then((list) => { document.getElementById('modelerCount').textContent = list.length; })
    .catch(() => {});
