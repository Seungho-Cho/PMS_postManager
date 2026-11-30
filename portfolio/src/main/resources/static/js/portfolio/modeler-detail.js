// 모델러 상세: 프로필(수상 경력/소개) + 작품 그리드(장르 탭) + 의뢰 정보(시작가/연락처)
const page = document.getElementById('page');
const modelerId = page.dataset.modelerId;
const loggedIn = page.dataset.loggedIn === 'true';

const ownerBar = document.getElementById('ownerBar');
const profilePanel = document.getElementById('profilePanel');
const commissionPanel = document.getElementById('commissionPanel');
const workGenreChips = document.getElementById('workGenreChips');
const workGrid = document.getElementById('workGrid');
const workEmpty = document.getElementById('workEmpty');

const ALL_WORKS = '전체';
let works = [];
let selectedTab = ALL_WORKS;

// 연락처 표시 순서와 링크 생성 (지역은 링크 없음)
const CONTACT_LINKS = {
    x: (v) => `https://x.com/${v.replace(/^@/, '')}`,
    instagram: (v) => `https://instagram.com/${v.replace(/^@/, '')}`,
    blog: (v) => v,
    mmz: (v) => v,
    email: (v) => `mailto:${v}`,
};

function renderProfile(m) {
    const awards = m.awards.length ? `
        <div class="pf-field">
            <h2 class="pf-section-label">수상 경력</h2>
            <ul class="pf-awards">
                ${m.awards.map((a) => `
                    <li><span class="pf-award-year">${escapeHtml(a.year)}</span>
                        <span>${escapeHtml(a.contest)} <span class="pf-award-prize">· ${escapeHtml(a.prize)}</span></span></li>`).join('')}
            </ul>
        </div>` : '';

    profilePanel.innerHTML = `
        <div class="pf-profile-head">
            ${pfAvatar(m.nickname, m.avatarUrl, 'pf-avatar-lg')}
            <div>
                <h1>${escapeHtml(m.nickname)}</h1>
                ${pfTags(m.genres)}
            </div>
        </div>
        ${awards}
        ${m.bio ? `<p class="pf-bio">${escapeHtml(m.bio)}</p>` : ''}`;
}

function renderPrices(m) {
    if (m.commissionStatus === 'CLOSED') {
        return '<p class="pf-note">지금은 작품 전시만 하고 있어요.</p>';
    }
    if (!m.priceVisible || !m.priceItems.length) {
        return '<p class="pf-note">가격은 문의 시 안내해 드려요.</p>';
    }
    const rows = m.priceItems.map((p) => {
        const isGrade = /^W\d$/.test(p.mode);
        const cls = isGrade ? 'pf-grade' : (p.mode === 'QUOTE' ? 'pf-muted' : 'pf-price');
        return `<div class="pf-price-row"><span>${escapeHtml(p.type)}</span><span class="${cls}">${escapeHtml(pfPriceItemText(p))}</span></div>`;
    }).join('');
    return `
        <div>
            <div class="pf-price-head">
                <h3>작업별 시작가</h3>
                ${m.priceUpdatedAt ? `<span class="pf-hint">${escapeHtml(m.priceUpdatedAt)} 갱신</span>` : ''}
            </div>
            ${rows}
            <p class="pf-note">표시된 금액·등급은 모델러가 직접 정한 시작 기준이에요. 키트 크기·개조 범위·키트 상태에 따라 달라지며, 최종 금액은 상담 후 확정돼요. 키트 구매비는 별도예요.</p>
        </div>`;
}

function renderContacts(m) {
    const items = PF_CONTACT_DEFS.filter((d) => m.contacts[d.key]).map((d) => {
        const value = m.contacts[d.key];
        const toLink = CONTACT_LINKS[d.key];
        const inner = `<span>${escapeHtml(d.label)}</span><span>${escapeHtml(value)}</span>`;
        return toLink
            ? `<a class="pf-contact" href="${escapeHtml(toLink(value))}" target="_blank" rel="noopener noreferrer">${inner}</a>`
            : `<div class="pf-contact">${inner}</div>`;
    }).join('');
    return `
        <div class="pf-contacts">
            <h3>연락처</h3>
            ${items}
            <p class="pf-note">의뢰는 위 연락처로 모델러에게 직접 문의해 주세요. 연락이 닿지 않거나 기본 상담이 먼저 필요하면 메이슨 오픈카톡으로 문의해 주세요. 운영진이 안내하고 모델러와 연결해 드려요.</p>
        </div>`;
}

function renderCommission(m) {
    commissionPanel.innerHTML = `
        <div class="pf-side-head"><h2>의뢰 정보</h2>${pfStatus(m.commissionStatus)}</div>
        ${renderPrices(m)}
        ${renderContacts(m)}
        <!-- TODO: 메이슨 오픈카톡 주소는 설정(app_configs)으로 관리 예정 -->
        <a href="#" class="pf-btn pf-btn-primary pf-btn-lg" id="openChatBtn">메이슨 오픈카톡으로 상담하기</a>`;
}

function renderWorkTabs() {
    const genres = [...new Set(works.flatMap((w) => w.genres))];
    workGenreChips.innerHTML = pfChips([ALL_WORKS, ...genres], new Set([selectedTab]));
}

function renderWorks() {
    const list = selectedTab === ALL_WORKS ? works : works.filter((w) => w.genres.includes(selectedTab));
    workGrid.innerHTML = list.map((w) => `
        <a href="/portfolio/works/${w.id}" class="pf-work-card">
            <span class="pf-work-thumb">${pfImg(w.photos[0], w.title)}</span>
            <span class="pf-work-info">
                <span class="pf-work-title">${escapeHtml(w.title)}</span>
                ${pfTags(w.genres)}
                <span class="pf-work-meta">${escapeHtml(pfWorkMeta(w))}</span>
                ${pfSale(w)}
            </span>
        </a>`).join('');
    workEmpty.hidden = works.length > 0;
}

workGenreChips.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-chip]');
    if (!chip) return;
    selectedTab = chip.dataset.chip;
    renderWorkTabs();
    renderWorks();
});

Promise.all([PortfolioApi.getModeler(modelerId), PortfolioApi.listWorks(modelerId)])
    .then(([modeler, list]) => {
        document.title = `${modeler.nickname} · 회원 포트폴리오`;
        renderProfile(modeler);
        renderCommission(modeler);
        works = list;
        renderWorkTabs();
        renderWorks();
        if (loggedIn) {
            PortfolioApi.getMyProfile().then((me) => { ownerBar.hidden = me.id !== modeler.id; });
        }
    })
    .catch((err) => {
        profilePanel.innerHTML = `<p class="pf-empty">${escapeHtml(err.message)}</p>`;
        commissionPanel.hidden = true;
    });
