// 전체 작품 목록: 검색(작품명·키트명·모델러 닉네임) + 판매/정렬 select + 장르 칩 + 더 보기(24개씩)
const PAGE_SIZE = 24;
const ALL_GENRES = '전체';

const searchInput = document.getElementById('q');
const saleSelect = document.getElementById('sale');
const sortSelect = document.getElementById('sort');
const genreChips = document.getElementById('genreChips');
const workGrid = document.getElementById('workGrid');
const resultCount = document.getElementById('resultCount');
const emptyMessage = document.getElementById('emptyMessage');
const moreBtn = document.getElementById('moreBtn');

let works = [];          // 최신순으로 받은 전체 목록
let selectedGenre = ALL_GENRES;
let visibleCount = PAGE_SIZE;

function renderGenreChips() {
    genreChips.innerHTML = pfChips([ALL_GENRES, ...PF_GENRES], new Set([selectedGenre]));
}

function renderCard(w) {
    return `
        <a href="/portfolio/works/${w.id}" class="pf-work-card">
            <span class="pf-work-thumb">${pfImg(w.photos[0], w.title)}</span>
            <span class="pf-work-info">
                <span class="pf-work-title">${escapeHtml(w.title)}</span>
                <span class="pf-work-author">${pfAvatar(w.modelerNickname, w.modelerAvatarUrl, 'pf-avatar-xs')}${escapeHtml(w.modelerNickname)}</span>
                ${pfTags(w.genres)}
                <span class="pf-work-meta">${escapeHtml(pfWorkMeta(w))}</span>
                ${pfSale(w)}
            </span>
        </a>`;
}

function filtered() {
    const keyword = searchInput.value.trim().toLowerCase();
    const sale = saleSelect.value;
    const list = works.filter((w) =>
        (selectedGenre === ALL_GENRES || w.genres.includes(selectedGenre))
        && (sale === 'ALL' || w.sale === sale)
        && (!keyword || [w.title, w.kitName, w.modelerNickname].join(' ').toLowerCase().includes(keyword)));
    return sortSelect.value === 'OLDEST' ? list.reverse() : list;
}

function render() {
    const list = filtered();
    workGrid.innerHTML = list.slice(0, visibleCount).map(renderCard).join('');
    resultCount.textContent = list.length;
    emptyMessage.hidden = list.length > 0;
    moreBtn.hidden = list.length <= visibleCount;
}

// 조건이 바뀌면 첫 페이지부터 다시
function resetAndRender() {
    visibleCount = PAGE_SIZE;
    render();
}

genreChips.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-chip]');
    if (!chip) return;
    selectedGenre = chip.dataset.chip;
    renderGenreChips();
    resetAndRender();
});
searchInput.addEventListener('input', resetAndRender);
saleSelect.addEventListener('change', resetAndRender);
sortSelect.addEventListener('change', resetAndRender);
moreBtn.addEventListener('click', () => {
    visibleCount += PAGE_SIZE;
    render();
});

renderGenreChips();

// 작품 등록 버튼: 로그인한 경우에만 표시. 모델러 정보 미등록이면 등록 화면 대신 안내 대화상자
const newWorkBtn = document.getElementById('newWorkBtn');
pfLoadMe(document.getElementById('page').dataset.loggedIn === 'true').then((me) => {
    if (me === undefined) return;
    newWorkBtn.hidden = false;
    newWorkBtn.addEventListener('click', () => {
        if (me) {
            location.href = '/portfolio/me/works/new';
        } else {
            pfOpenDialog(document.getElementById('needProfileDialog'));
        }
    });
});

PortfolioApi.listAllWorks()
    .then((list) => {
        works = list;
        render();
    })
    .catch((err) => {
        emptyMessage.textContent = err.message;
        emptyMessage.hidden = false;
    });
