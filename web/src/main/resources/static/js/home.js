// 홈: 최근 공개 작품 12개 + 의뢰 받는 중인 모델러 6명을 각각 가로 캐러셀로 보여준다.
// 데이터·렌더링 헬퍼는 포트폴리오 공통(common.js의 PortfolioApi, pfImg 등)을 그대로 쓴다.
const RECENT_LIMIT = 12;
const MODELER_LIMIT = 6;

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

// 대표 이미지(최신 공개 작품 1장) → 프로필·이름 → 장르 → 첫 작업 유형의 시작가
function renderModeler(m) {
    const cover = m.coverUrls[0];
    const price = pfCardPriceItems(m)[0];
    return `
        <a role="listitem" href="/portfolio/modelers/${m.id}" class="home-modeler">
            <span class="home-modeler-cover">
                ${cover
                    ? `<img src="${escapeHtml(cover)}" alt="${escapeHtml(`${m.nickname}의 대표 작품`)}" loading="lazy">`
                    : '<span class="home-modeler-empty">이미지 없음</span>'}
            </span>
            <span class="home-modeler-body">
                ${pfAvatar(m.nickname, m.avatarUrl)}
                <span class="home-modeler-name">${escapeHtml(m.nickname)}</span>
                <span class="home-tags">${m.genres.map((g) => `<span class="home-tag">${escapeHtml(g)}</span>`).join('')}</span>
                ${price ? `<span class="home-modeler-price"><span>${escapeHtml(price.type)}</span><b>${escapeHtml(price.text)}</b></span>` : ''}
            </span>
        </a>`;
}

// → 버튼은 보이는 폭의 80%씩 이동. 끝에 닿으면 버튼과 오른쪽 페이드를 없앤다(.is-end)
function setupScroller(scroller) {
    const row = scroller.querySelector('.home-row');
    const next = scroller.querySelector('.home-next');
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
    const update = () => {
        const atEnd = row.scrollLeft + row.clientWidth >= row.scrollWidth - 4;
        scroller.classList.toggle('is-end', atEnd);
        next.hidden = atEnd;
    };
    next.addEventListener('click', () => row.scrollBy({
        left: row.clientWidth * 0.8,
        behavior: reduceMotion.matches ? 'auto' : 'smooth',
    }));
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
    })
    .catch((err) => showError('recentRow', 'recentEmpty', err.message));

PortfolioApi.listModelers({ status: 'OPEN' })
    .then((list) => {
        const open = list.slice(0, MODELER_LIMIT);
        fillRow('modelerRow', 'modelerEmpty', open.map(renderModeler).join(''), open.length === 0);
    })
    .catch((err) => showError('modelerRow', 'modelerEmpty', err.message));
