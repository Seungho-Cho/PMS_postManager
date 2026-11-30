// 모델러 목록: 닉네임 검색 + 작업 유형/의뢰 상태 select + 장르 칩(단일 선택) 필터
const ALL = '전체';

const searchInput = document.getElementById('q');
const workTypeSelect = document.getElementById('workType');
const statusSelect = document.getElementById('status');
const genreChips = document.getElementById('genreChips');
const modelerGrid = document.getElementById('modelerGrid');
const resultCount = document.getElementById('resultCount');
const emptyMessage = document.getElementById('emptyMessage');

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

let requestSeq = 0;
let keywordTimer = null;

// 필터는 서버(QueryDSL)에서 적용. 응답이 늦게 도착해도 마지막 요청 결과만 반영
function applyFilters() {
    const seq = ++requestSeq;
    PortfolioApi.listModelers({
        keyword: searchInput.value.trim(),
        genre: selectedGenre,
        workType: workTypeSelect.value,
        status: statusSelect.value,
    })
        .then((list) => {
            if (seq !== requestSeq) return;
            modelerGrid.innerHTML = list.map(renderCard).join('');
            resultCount.textContent = list.length;
            emptyMessage.textContent = '조건에 맞는 모델러가 아직 없어요.';
            emptyMessage.hidden = list.length > 0;
        })
        .catch((err) => {
            if (seq !== requestSeq) return;
            modelerGrid.innerHTML = '';
            emptyMessage.textContent = err.message;
            emptyMessage.hidden = false;
        });
}

genreChips.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-chip]');
    if (!chip) return;
    selectedGenre = chip.dataset.chip;
    renderGenreChips();
    applyFilters();
});
// 검색어는 입력이 멈춘 뒤 한 번만 요청
searchInput.addEventListener('input', () => {
    clearTimeout(keywordTimer);
    keywordTimer = setTimeout(applyFilters, 250);
});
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

applyFilters();
