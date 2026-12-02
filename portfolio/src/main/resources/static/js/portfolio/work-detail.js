// 작품 상세: 사진 캐러셀(이전/다음·세로 썸네일·크게 보기) + 작품 정보 + 링크 복사 + 같은 모델러의 다른 작품
const page = document.getElementById('page');
const workId = Number(page.dataset.workId);

const backLink = document.getElementById('backLink');
const gallery = document.getElementById('gallery');
const galleryMain = document.getElementById('galleryMain');
const galleryCount = document.getElementById('galleryCount');
const galleryThumbs = document.getElementById('galleryThumbs');
const viewer = document.getElementById('viewer');
const viewerImage = document.getElementById('viewerImage');
const viewerCount = document.getElementById('viewerCount');
const viewerThumbs = document.getElementById('viewerThumbs');
const workInfo = document.getElementById('workInfo');
const otherWorksSection = document.getElementById('otherWorksSection');
const otherWorks = document.getElementById('otherWorks');

let photos = []; // { imageUrl, thumbUrl } — 큰 사진은 2048px, 썸네일 목록은 600px 썸네일
let current = 0;
let viewerOpener = null;

// 끝에서 처음으로(처음에서 끝으로) 순환
function go(index) {
    const n = photos.length;
    if (!n) return;
    current = ((index % n) + n) % n;
    renderGallery();
}

// 썸네일 목록 안에서만 스크롤 (scrollIntoView는 페이지 전체까지 움직여서 쓰지 않음)
function keepInView(container, el) {
    if (!el) return;
    const c = container.getBoundingClientRect();
    const r = el.getBoundingClientRect();
    let top = 0;
    let left = 0;
    if (r.top < c.top) top = r.top - c.top;
    else if (r.bottom > c.bottom) top = r.bottom - c.bottom;
    if (r.left < c.left) left = r.left - c.left;
    else if (r.right > c.right) left = r.right - c.right;
    if (top || left) container.scrollBy({ top, left, behavior: 'smooth' });
}

function renderGallery() {
    const photo = photos[current];
    const label = `작품 사진 ${current + 1} / ${photos.length}`;
    galleryMain.innerHTML = pfImg(photo?.imageUrl, label);
    galleryCount.textContent = `${current + 1} / ${photos.length}`;
    galleryThumbs.innerHTML = photos.map((p, i) => `
        <button type="button" class="pf-gallery-thumb" data-index="${i}" aria-pressed="${i === current}" aria-label="${i + 1}번 사진 보기">
            ${pfImg(p.thumbUrl, '')}
        </button>`).join('');
    gallery.querySelectorAll('.pf-gallery-nav').forEach((b) => { b.hidden = photos.length < 2; });
    keepInView(galleryThumbs, galleryThumbs.querySelector('[aria-pressed="true"]'));
    if (!viewer.hidden) renderViewer();
}

function renderViewer() {
    const photo = photos[current];
    viewerImage.src = photo?.imageUrl || '';
    viewerImage.alt = `작품 사진 ${current + 1} / ${photos.length}`;
    viewerCount.textContent = `${current + 1} / ${photos.length}`;
    viewerThumbs.innerHTML = photos.map((p, i) => `
        <button type="button" class="pf-viewer-thumb" data-index="${i}" aria-current="${i === current}" aria-label="${i + 1}번 사진 보기">
            ${pfImg(p.thumbUrl, '')}
        </button>`).join('');
    viewer.querySelectorAll('.is-nav').forEach((b) => { b.hidden = photos.length < 2; });
    keepInView(viewerThumbs, viewerThumbs.querySelector('[aria-current="true"]'));
}

function openViewer() {
    if (!photos[current]?.imageUrl) return;
    viewerOpener = document.activeElement;
    viewer.hidden = false;
    document.body.classList.add('pf-modal-open');
    renderViewer();
    viewer.focus();
}

function closeViewer() {
    viewer.hidden = true;
    document.body.classList.remove('pf-modal-open');
    viewerOpener?.focus();
}

// 키보드: ← → 사진 이동, Esc 크게 보기 닫기
function onArrowKey(e) {
    if (e.key === 'ArrowLeft') { e.preventDefault(); go(current - 1); }
    else if (e.key === 'ArrowRight') { e.preventDefault(); go(current + 1); }
}

gallery.addEventListener('keydown', onArrowKey);
gallery.addEventListener('click', (e) => {
    const nav = e.target.closest('.pf-gallery-nav');
    if (nav) return go(current + Number(nav.dataset.step));
    const thumb = e.target.closest('[data-index]');
    if (thumb) return go(Number(thumb.dataset.index));
    if (e.target.closest('#openViewerBtn') || e.target.closest('#galleryMain')) openViewer();
});
viewer.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') closeViewer();
    else onArrowKey(e);
});
viewer.addEventListener('click', (e) => {
    const nav = e.target.closest('.is-nav');
    if (nav) return go(current + Number(nav.dataset.step));
    const thumb = e.target.closest('[data-index]');
    if (thumb) return go(Number(thumb.dataset.index));
    if (e.target.closest('#closeViewerBtn')) closeViewer();
});

function renderInfo(work, modeler) {
    // 작업 기간·판매 행은 입력된 경우에만 표시
    const kit = [work.maker, work.kitName].filter(Boolean).join(' · ');
    const rows = [
        ['키트', kit],
        ['스케일', work.scale],
        ['완성', work.completedAt],
        ['작업 기간', work.workPeriod],
    ].filter(([, v]) => v).map(([k, v]) => `<dt>${k}</dt><dd>${escapeHtml(v)}</dd>`).join('');
    const sale = pfSale(work);

    workInfo.innerHTML = `
        <div class="pf-field">
            ${pfTags(work.genres)}
            <div class="pf-work-title-row">
                <h1>${escapeHtml(work.title)}</h1>
                <span class="pf-copy-wrap">
                    <button type="button" class="pf-btn pf-btn-ghost pf-btn-icon pf-copy-btn" id="copyBtn" aria-label="작품 링크 복사" title="링크 복사">
                        <svg aria-hidden="true" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"></path><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"></path></svg>
                    </button>
                    <span class="pf-copy-toast" role="status" id="copyToast" hidden>링크를 복사했어요</span>
                </span>
            </div>
            <a href="/portfolio/modelers/${modeler.id}" class="pf-author-link">
                ${pfAvatar(modeler.nickname, modeler.avatarUrl, 'pf-avatar-sm')}${escapeHtml(modeler.nickname)}
            </a>
            ${work.mine ? `<a href="/portfolio/me/works/${work.id}/edit" class="pf-btn pf-btn-ghost" style="align-self: flex-start">작품 수정</a>` : ''}
        </div>
        <dl class="pf-spec">
            ${rows}
            ${sale ? `<dt>판매</dt><dd>${sale}</dd>` : ''}
        </dl>
        ${work.description?.trim() ? `
            <section class="pf-panel pf-desc-card" aria-label="작품 설명">
                <h2 class="pf-section-label">작품 설명</h2>
                <p class="pf-bio">${escapeHtml(work.description)}</p>
            </section>` : ''}
        ${renderLinks(work.links)}`;

    document.getElementById('copyBtn').addEventListener('click', copyLink);
}

// 관련 링크: 사이트 이름(주소로 자동) + 제목(없으면 '게시글 보기') + 호스트. 서버가 http(s)만 받지만 화면에서도 한 번 더 거름
function renderLinks(links) {
    const safe = (links || []).filter((l) => /^https?:\/\//i.test(l.url));
    if (!safe.length) return '';
    const items = safe.map((l) => {
        const host = pfLinkHost(l.url);
        return `
            <a href="${escapeHtml(l.url)}" target="_blank" rel="noopener noreferrer" class="pf-ext-link">
                <span class="pf-ext-link-site">${escapeHtml(pfLinkSite(host))}</span>
                <span class="pf-ext-link-text">
                    <span class="pf-ext-link-title">${escapeHtml(l.title || '게시글 보기')}</span>
                    <span class="pf-ext-link-host">${escapeHtml(host)}</span>
                </span>
                <svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 17 17 7"></path><polyline points="8 7 17 7 17 16"></polyline></svg>
            </a>`;
    }).join('');
    return `<div class="pf-ext-links"><h3 class="pf-section-label">관련 링크</h3>${items}</div>`;
}

// 링크 복사: 체크 표시 + 말풍선 2초
function copyLink() {
    const btn = document.getElementById('copyBtn');
    const toast = document.getElementById('copyToast');
    const done = () => {
        btn.classList.add('is-copied');
        btn.setAttribute('aria-label', '링크를 복사했어요');
        toast.hidden = false;
        setTimeout(() => {
            btn.classList.remove('is-copied');
            btn.setAttribute('aria-label', '작품 링크 복사');
            toast.hidden = true;
        }, 2000);
    };
    navigator.clipboard.writeText(location.href).then(done).catch(() => {
        toast.textContent = '복사하지 못했어요. 주소창의 링크를 직접 복사해 주세요.';
        toast.hidden = false;
    });
}

// 현재 작품 제외 최근 4개. 카드는 전체 작품 목록과 같은 형식 (같은 모델러라 작성자 줄만 생략)
function renderOtherWorks(list, modelerId) {
    const others = list.filter((w) => w.id !== workId).slice(0, 4);
    otherWorksSection.hidden = others.length === 0;
    document.getElementById('otherWorksAllLink').href = `/portfolio/modelers/${modelerId}`;
    otherWorks.innerHTML = others.map((w) => `
        <a href="/portfolio/works/${w.id}" class="pf-work-card">
            <span class="pf-work-thumb">${pfImg(w.photos[0], w.title)}</span>
            <span class="pf-work-info">
                <span class="pf-work-title">${escapeHtml(w.title)}</span>
                ${pfTags(w.genres)}
                <span class="pf-work-meta">${escapeHtml(pfWorkMeta(w))}</span>
                ${pfCardSale(w)}
            </span>
        </a>`).join('');
}

PortfolioApi.getWork(workId)
    .then((work) => Promise.all([work, PortfolioApi.getModeler(work.modelerId), PortfolioApi.listWorks(work.modelerId)]))
    .then(([work, modeler, list]) => {
        document.title = `${work.title} · ${modeler.nickname}`;
        backLink.href = `/portfolio/modelers/${modeler.id}`;
        backLink.textContent = `← ${modeler.nickname}의 포트폴리오`;
        photos = work.photoItems.length ? work.photoItems : [{ imageUrl: null, thumbUrl: null }];
        current = work.coverIndex || 0; // 첫 화면은 대표 사진
        renderGallery();
        renderInfo(work, modeler);
        renderOtherWorks(list, modeler.id);
    })
    .catch((err) => {
        workInfo.innerHTML = `<p class="pf-empty">${escapeHtml(err.message)}</p>`;
    });
