// 작품 상세: 사진 갤러리(썸네일 선택) + 작품 정보 + 링크 복사 + 같은 모델러의 다른 작품
const page = document.getElementById('page');
const workId = Number(page.dataset.workId);

const backLink = document.getElementById('backLink');
const galleryMain = document.getElementById('galleryMain');
const galleryThumbs = document.getElementById('galleryThumbs');
const workInfo = document.getElementById('workInfo');
const otherWorksSection = document.getElementById('otherWorksSection');
const otherWorks = document.getElementById('otherWorks');

let photos = [];
let current = 0;

function renderGallery() {
    galleryMain.innerHTML = pfImg(photos[current], `작품 사진 ${current + 1} / ${photos.length}`);
    galleryThumbs.innerHTML = photos.map((url, i) => `
        <button type="button" class="pf-gallery-thumb" data-index="${i}" aria-pressed="${i === current}" aria-label="${i + 1}번 사진 보기">
            ${pfImg(url, '')}
        </button>`).join('');
}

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
        ${work.description ? `<p class="pf-bio">${escapeHtml(work.description)}</p>` : ''}`;

    document.getElementById('copyBtn').addEventListener('click', copyLink);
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

function renderOtherWorks(list) {
    const others = list.filter((w) => w.id !== workId).slice(0, 4);
    otherWorksSection.hidden = others.length === 0;
    otherWorks.innerHTML = others.map((w) => `
        <a href="/portfolio/works/${w.id}" class="pf-work-card">
            <span class="pf-work-thumb">${pfImg(w.photos[0], w.title)}</span>
            <span class="pf-work-title">${escapeHtml(w.title)}</span>
            ${pfTags(w.genres)}
        </a>`).join('');
}

galleryThumbs.addEventListener('click', (e) => {
    const thumb = e.target.closest('[data-index]');
    if (!thumb) return;
    current = Number(thumb.dataset.index);
    renderGallery();
});

PortfolioApi.getWork(workId)
    .then((work) => Promise.all([work, PortfolioApi.getModeler(work.modelerId), PortfolioApi.listWorks(work.modelerId)]))
    .then(([work, modeler, list]) => {
        document.title = `${work.title} · ${modeler.nickname}`;
        backLink.href = `/portfolio/modelers/${modeler.id}`;
        backLink.textContent = `← ${modeler.nickname}의 포트폴리오`;
        photos = work.photos.length ? work.photos : [null];
        current = work.coverIndex || 0; // 첫 화면은 대표 사진
        renderGallery();
        renderInfo(work, modeler);
        renderOtherWorks(list);
    })
    .catch((err) => {
        workInfo.innerHTML = `<p class="pf-empty">${escapeHtml(err.message)}</p>`;
    });
