// 모델러 목록: 닉네임 검색 + 작업 유형/의뢰 상태 select + 장르 칩(단일 선택) 필터
const ALL = '전체';

const searchInput = document.getElementById('q');
const workTypeSelect = document.getElementById('workType');
const statusSelect = document.getElementById('status');
const genreChips = document.getElementById('genreChips');
const modelerGrid = document.getElementById('modelerGrid');
const resultCount = document.getElementById('resultCount');
const emptyMessage = document.getElementById('emptyMessage');

let modelers = [];
let selectedGenre = ALL;

function fillSelect(select, options) {
    select.innerHTML = options.map((o) => `<option value="${escapeHtml(o.value)}">${escapeHtml(o.label)}</option>`).join('');
}

function renderGenreChips() {
    genreChips.innerHTML = pfChips([ALL, ...PF_GENRES], new Set([selectedGenre]));
}

function renderCover(modeler) {
    const urls = modeler.coverUrls.length ? modeler.coverUrls : [null];
    const imgs = urls.map((url, i) => pfImg(url, i === 0 ? `${modeler.nickname}의 대표 작품` : '')).join('');
    return `<div class="pf-cover pf-cover-${urls.length}">${imgs}</div>`;
}

function renderCard(m) {
    return `
        <a href="/portfolio/modelers/${m.id}" class="pf-modeler-card">
            ${renderCover(m)}
            <div class="pf-modeler-body">
                <span class="pf-modeler-name">${pfAvatar(m.nickname, m.avatarUrl)}${escapeHtml(m.nickname)}</span>
                ${pfTags(m.genres)}
                <div class="pf-modeler-foot">
                    <span>${escapeHtml(pfRepresentativePrice(m))}</span>
                    ${pfStatus(m.commissionStatus)}
                </div>
            </div>
        </a>`;
}

function applyFilters() {
    const keyword = searchInput.value.trim().toLowerCase();
    const workType = workTypeSelect.value;
    const status = statusSelect.value;

    const list = modelers.filter((m) =>
        (!keyword || m.nickname.toLowerCase().includes(keyword))
        && (selectedGenre === ALL || m.genres.includes(selectedGenre))
        && (workType === ALL || m.priceItems.some((p) => p.type === workType))
        && (status === ALL || m.commissionStatus === status));

    modelerGrid.innerHTML = list.map(renderCard).join('');
    resultCount.textContent = list.length;
    emptyMessage.hidden = list.length > 0;
}

genreChips.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-chip]');
    if (!chip) return;
    selectedGenre = chip.dataset.chip;
    renderGenreChips();
    applyFilters();
});
searchInput.addEventListener('input', applyFilters);
workTypeSelect.addEventListener('change', applyFilters);
statusSelect.addEventListener('change', applyFilters);

fillSelect(workTypeSelect, [ALL, ...PF_WORK_TYPES].map((t) => ({ value: t, label: t })));
fillSelect(statusSelect, [{ value: ALL, label: ALL },
    ...Object.entries(PF_COMMISSION_STATUS).map(([value, s]) => ({ value, label: s.filterLabel }))]);
renderGenreChips();

// 로그인한 경우에만 버튼 표시: 모델러 정보 등록 전이면 '등록', 등록 후면 '수정'
pfLoadMe(document.getElementById('page').dataset.loggedIn === 'true').then((me) => {
    if (me === undefined) return;
    document.getElementById(me ? 'editProfileBtn' : 'registerProfileBtn').hidden = false;
});

PortfolioApi.listModelers()
    .then((list) => {
        modelers = list;
        applyFilters();
    })
    .catch((err) => {
        emptyMessage.textContent = err.message;
        emptyMessage.hidden = false;
    });
