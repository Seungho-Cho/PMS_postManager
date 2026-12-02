// 전체 작품 목록: 검색(작품명·키트명·모델러 닉네임) + 판매/정렬 select + 장르 칩 + 더 보기(서버 페이지 24개씩)
const ALL_GENRES = '전체';

const searchInput = document.getElementById('q');
const saleSelect = document.getElementById('sale');
const sortSelect = document.getElementById('sort');
const genreChips = document.getElementById('genreChips');
const workGrid = document.getElementById('workGrid');
const resultCount = document.getElementById('resultCount');
const emptyMessage = document.getElementById('emptyMessage');
const moreBtn = document.getElementById('moreBtn');

let works = [];          // 지금까지 불러온 작품 (더 보기로 누적)
let selectedGenre = ALL_GENRES;
let currentPage = 0;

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
                ${pfCardSale(w)}
            </span>
        </a>`;
}

let requestSeq = 0;
let keywordTimer = null;
// 검색어·판매·정렬 중 기본값이 아닌 조건 수 (장르는 칩으로 항상 보여서 제외)
const updateFilterToggle = pfSetupFilterToggle(() =>
    [searchInput.value.trim(), saleSelect.value !== 'ALL', sortSelect.value !== 'NEWEST'].filter(Boolean).length);

// 서버에서 검색·필터·정렬·페이지(24개) 처리. append면 '더 보기'로 이어 붙임, 아니면 첫 페이지부터 다시
function load(append) {
    const seq = ++requestSeq;
    const page = append ? currentPage + 1 : 0;
    moreBtn.disabled = true;
    updateFilterToggle();
    PortfolioApi.listAllWorks({
        keyword: searchInput.value.trim(),
        genre: selectedGenre,
        sale: saleSelect.value,
        sort: sortSelect.value,
    }, page)
        .then((res) => {
            if (seq !== requestSeq) return; // 늦게 도착한 이전 요청 결과는 버림
            currentPage = page;
            works = append ? works.concat(res.works) : res.works;
            workGrid.innerHTML = works.map(renderCard).join('');
            resultCount.textContent = res.totalCount;
            emptyMessage.textContent = '조건에 맞는 작품이 아직 없어요.';
            emptyMessage.hidden = works.length > 0;
            moreBtn.hidden = !res.hasNext;
        })
        .catch((err) => {
            if (seq !== requestSeq) return;
            emptyMessage.textContent = err.message;
            emptyMessage.hidden = false;
        })
        .finally(() => { moreBtn.disabled = false; });
}

const resetAndRender = () => load(false);

genreChips.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-chip]');
    if (!chip) return;
    selectedGenre = chip.dataset.chip;
    renderGenreChips();
    resetAndRender();
});
searchInput.addEventListener('input', () => {
    clearTimeout(keywordTimer);
    keywordTimer = setTimeout(resetAndRender, 250);
});
saleSelect.addEventListener('change', resetAndRender);
sortSelect.addEventListener('change', resetAndRender);
moreBtn.addEventListener('click', () => load(true));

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

load(false);
