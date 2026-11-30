// 작품 등록: 사진 목록(업로드/디스코드/MMZ → 한 목록, 순서 끌기·키보드 이동, 대표 지정, 삭제) + 작품 정보 + 공개/판매
const MAX_PHOTOS = 30;
const MAX_FILE_BYTES = 10 * 1024 * 1024;
const MAKERS = ['반다이', '타미야', '하세가와', '아카데미', '드래곤', '트럼페터', '에두아드', '웨이브', '고토부키야'];

const form = document.getElementById('workForm');
const formMessage = document.getElementById('formMessage');
const photoInput = document.getElementById('photoInput');
const dropzone = document.getElementById('dropzone');
const photoListArea = document.getElementById('photoListArea');
const photoList = document.getElementById('photoList');
const photoCount = document.getElementById('photoCount');
const photoEmpty = document.getElementById('photoEmpty');
const genreChips = document.getElementById('genreChips');
const descInput = document.getElementById('description');
const forSaleInput = document.getElementById('forSale');
const salePriceInput = document.getElementById('salePrice');
const priceHiddenInput = document.getElementById('priceHidden');

// photo: { id, source: 'UPLOAD'|'DISCORD'|'MMZ', url, file? }
let photos = [];
let coverId = null;
let nextPhotoId = 1;
let dragIndex = null;
const selectedGenres = new Set();

function showMessage(text, type) {
    formMessage.textContent = text;
    formMessage.className = `pf-form-message is-${type}`;
}

// ---------- 사진 목록 ----------
function addPhotos(items) {
    const room = MAX_PHOTOS - photos.length;
    if (items.length > room) showMessage(`사진은 최대 ${MAX_PHOTOS}장이라 ${room}장만 넣었어요.`, 'error');
    items.slice(0, Math.max(room, 0)).forEach((item) => photos.push({ id: nextPhotoId++, ...item }));
    if (coverId === null && photos.length) coverId = photos[0].id;
    renderPhotos();
}

function movePhoto(from, to) {
    const [item] = photos.splice(from, 1);
    photos.splice(to, 0, item);
    renderPhotos();
}

function removePhoto(index) {
    const [removed] = photos.splice(index, 1);
    if (removed.url?.startsWith('blob:')) URL.revokeObjectURL(removed.url);
    if (removed.id === coverId) coverId = photos.length ? photos[0].id : null; // 대표를 지우면 첫 장이 대표
    renderPhotos();
}

function renderPhotos() {
    photoListArea.hidden = photos.length === 0;
    photoEmpty.hidden = photos.length > 0;
    photoCount.textContent = `${photos.length} / ${MAX_PHOTOS}`;
    photoList.innerHTML = photos.map((p, i) => {
        const isCover = p.id === coverId;
        return `
            <li class="pf-photo-item" draggable="true" data-index="${i}">
                <button type="button" class="pf-drag-handle" data-action="handle" aria-label="${i + 1}번 사진 순서 바꾸기. 위아래 화살표 키로도 옮길 수 있어요">⠿</button>
                <span class="pf-photo-no" aria-hidden="true">${i + 1}</span>
                <div class="pf-photo-box">
                    <button type="button" class="pf-photo-btn" data-action="cover" aria-pressed="${isCover}" aria-label="${i + 1}번 사진${isCover ? ', 대표 사진' : ', 누르면 대표 사진으로'}">
                        ${pfImg(p.url, '')}
                        ${isCover ? '<span class="pf-cover-badge">대표</span>' : ''}
                    </button>
                    <button type="button" class="pf-photo-remove" data-action="remove" aria-label="${i + 1}번 사진 삭제">✕</button>
                </div>
                <span class="pf-photo-hint">${isCover ? '대표 사진 · 목록과 작품 페이지 첫 화면에 보여요' : '사진을 누르면 대표 사진이 돼요'}</span>
            </li>`;
    }).join('');
}

photoList.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    const index = Number(btn.closest('[data-index]').dataset.index);
    if (btn.dataset.action === 'cover') {
        coverId = photos[index].id;
        renderPhotos();
    } else if (btn.dataset.action === 'remove') {
        removePhoto(index);
    }
});

// 키보드: 핸들에서 위/아래 화살표로 이동
photoList.addEventListener('keydown', (e) => {
    if (e.target.dataset.action !== 'handle') return;
    const d = e.key === 'ArrowUp' ? -1 : e.key === 'ArrowDown' ? 1 : 0;
    if (!d) return;
    e.preventDefault();
    const from = Number(e.target.closest('[data-index]').dataset.index);
    const to = from + d;
    if (to < 0 || to >= photos.length) return;
    movePhoto(from, to);
    photoList.querySelector(`[data-index="${to}"] [data-action="handle"]`).focus();
});

// 마우스: 끌어서 순서 변경 (드롭 위치 위쪽에 표시선)
photoList.addEventListener('dragstart', (e) => {
    const item = e.target.closest('[data-index]');
    if (!item) return;
    dragIndex = Number(item.dataset.index);
    item.classList.add('is-dragging');
    e.dataTransfer.effectAllowed = 'move';
    e.dataTransfer.setData('text/plain', String(dragIndex));
});
photoList.addEventListener('dragover', (e) => {
    const item = e.target.closest('[data-index]');
    if (!item || dragIndex === null) return;
    e.preventDefault();
    photoList.querySelectorAll('.is-drop-target').forEach((el) => el.classList.remove('is-drop-target'));
    if (Number(item.dataset.index) !== dragIndex) item.classList.add('is-drop-target');
});
photoList.addEventListener('drop', (e) => {
    const item = e.target.closest('[data-index]');
    if (!item || dragIndex === null) return;
    e.preventDefault();
    const to = Number(item.dataset.index);
    if (to !== dragIndex) movePhoto(dragIndex, to);
});
photoList.addEventListener('dragend', () => {
    dragIndex = null;
    renderPhotos();
});

// ---------- 내 컴퓨터에서 올리기 (클릭/드래그 앤 드롭) ----------
function addFiles(fileList) {
    const files = [...fileList].filter((f) => f.type.startsWith('image/'));
    const tooBig = files.filter((f) => f.size > MAX_FILE_BYTES);
    if (tooBig.length) showMessage(`10MB가 넘는 사진 ${tooBig.length}장은 빼고 넣었어요.`, 'error');
    // 미리보기용 blob URL만 만든다 (실제 업로드는 백엔드 연결 후 등록 시점에)
    addPhotos(files.filter((f) => f.size <= MAX_FILE_BYTES).map((file) => ({ source: 'UPLOAD', url: URL.createObjectURL(file), file })));
}

photoInput.addEventListener('change', () => {
    addFiles(photoInput.files);
    photoInput.value = '';
});
dropzone.addEventListener('dragover', (e) => {
    e.preventDefault();
    dropzone.classList.add('is-over');
});
dropzone.addEventListener('dragleave', () => dropzone.classList.remove('is-over'));
dropzone.addEventListener('drop', (e) => {
    e.preventDefault();
    dropzone.classList.remove('is-over');
    addFiles(e.dataTransfer.files);
});

// ---------- 모달 공통 ----------
let modalOpener = null;
function openModal(modal) {
    modalOpener = document.activeElement;
    modal.hidden = false;
    document.body.classList.add('pf-modal-open'); // 뒤 페이지 스크롤 잠금
    modal.querySelector('[data-close]').focus();
}
function closeModal(modal) {
    modal.hidden = true;
    document.body.classList.remove('pf-modal-open');
    modalOpener?.focus(); // 연 버튼으로 포커스 복귀
}
document.querySelectorAll('.preview-modal-backdrop').forEach((modal) => {
    modal.addEventListener('click', (e) => {
        if (e.target === modal || e.target.closest('[data-close]')) closeModal(modal);
    });
    modal.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeModal(modal); });
});

// ---------- 디스코드에서 가져오기 ----------
const discordModal = document.getElementById('discordModal');
const discordStep1 = document.getElementById('discordStep1');
const discordStep2 = document.getElementById('discordStep2');
const discordPostList = document.getElementById('discordPostList');
const discordPhotoGrid = document.getElementById('discordPhotoGrid');
const discordNextBtn = document.getElementById('discordNextBtn');
const discordAddBtn = document.getElementById('discordAddBtn');
let discordPosts = [];
let discordSelected = null;
let discordChecked = [];

function renderDiscordPosts() {
    discordPostList.innerHTML = discordPosts.map((p) => `
        <button type="button" class="pf-post-option" role="option" data-post="${p.id}" aria-selected="${p.id === discordSelected?.id}">
            <span class="pf-post-thumb">${pfImg(null, '')}</span>
            <span class="pf-post-text"><strong>${escapeHtml(p.title)}</strong><span>${escapeHtml(p.tags)} · 사진 ${p.photoCount}장</span></span>
        </button>`).join('');
    discordNextBtn.disabled = !discordSelected;
}

function renderDiscordPhotos() {
    const count = discordChecked.filter(Boolean).length;
    document.getElementById('discordSelTitle').textContent = discordSelected.title;
    document.getElementById('discordCheckedCount').textContent = `${count}장 선택`;
    discordPhotoGrid.innerHTML = discordChecked.map((on, i) => `
        <button type="button" class="pf-pick" data-pick="${i}" aria-pressed="${on}" aria-label="사진 ${i + 1} ${on ? '선택됨' : '선택 안 됨'}">${pfImg(null, '')}</button>`).join('');
    discordAddBtn.textContent = `${count}장 넣기`;
    discordAddBtn.disabled = count === 0;
}

function showDiscordStep(step) {
    discordStep1.hidden = step !== 1;
    discordStep2.hidden = step !== 2;
    discordNextBtn.hidden = step !== 1;
    discordAddBtn.hidden = step !== 2;
    if (step === 2) {
        discordChecked = Array(discordSelected.photoCount).fill(true);
        renderDiscordPhotos();
    }
}

document.getElementById('openDiscordBtn').addEventListener('click', () => {
    PortfolioApi.listMyDiscordPosts().then((posts) => {
        discordPosts = posts;
        discordSelected = posts[0] || null;
        renderDiscordPosts();
        showDiscordStep(1);
        openModal(discordModal);
    });
});
discordPostList.addEventListener('click', (e) => {
    const option = e.target.closest('[data-post]');
    if (!option) return;
    discordSelected = discordPosts.find((p) => p.id === Number(option.dataset.post));
    renderDiscordPosts();
});
// TODO: 글 링크로 찾기는 봇 연동 후 구현. 지금은 링크가 있으면 첫 번째 글을 고른 것으로 처리
document.getElementById('discordFindBtn').addEventListener('click', () => {
    if (!document.getElementById('discordLink').value.trim() || !discordPosts.length) return;
    discordSelected = discordPosts[0];
    showDiscordStep(2);
});
discordNextBtn.addEventListener('click', () => showDiscordStep(2));
document.getElementById('discordBackBtn').addEventListener('click', () => showDiscordStep(1));
discordPhotoGrid.addEventListener('click', (e) => {
    const pick = e.target.closest('[data-pick]');
    if (!pick) return;
    const i = Number(pick.dataset.pick);
    discordChecked[i] = !discordChecked[i];
    renderDiscordPhotos();
});
discordAddBtn.addEventListener('click', () => {
    addPhotos(discordChecked.filter(Boolean).map(() => ({ source: 'DISCORD', url: null })));
    closeModal(discordModal);
});

// ---------- MMZ에서 가져오기 (링크 검사는 서버가 등록 시점에) ----------
const mmzModal = document.getElementById('mmzModal');
const mmzLinks = document.getElementById('mmzLinks');
const mmzStatus = document.getElementById('mmzStatus');
const mmzAddBtn = document.getElementById('mmzAddBtn');
const toggleGuideBtn = document.getElementById('toggleGuideBtn');

function parseMmzLinks() {
    return [...new Set(mmzLinks.value.split(/[\s,]+/).map((t) => t.trim()).filter(Boolean))];
}

function updateMmzStatus() {
    const links = parseMmzLinks();
    const room = MAX_PHOTOS - photos.length;
    const n = Math.min(links.length, room);
    mmzStatus.textContent = links.length
        ? `링크 ${links.length}개${links.length > room ? ` · ${room}장만 더 넣을 수 있어요` : ''}`
        : '복사한 링크를 붙여넣으세요.';
    mmzAddBtn.textContent = n ? `${n}장 넣기` : '사진 넣기';
    mmzAddBtn.disabled = n === 0;
}

document.getElementById('openMmzBtn').addEventListener('click', () => {
    updateMmzStatus();
    openModal(mmzModal);
});
mmzLinks.addEventListener('input', updateMmzStatus);
toggleGuideBtn.addEventListener('click', () => {
    const guide = document.getElementById('mmzGuide');
    guide.hidden = !guide.hidden;
    toggleGuideBtn.setAttribute('aria-expanded', String(!guide.hidden));
});
mmzAddBtn.addEventListener('click', () => {
    addPhotos(parseMmzLinks().map((url) => ({ source: 'MMZ', url })));
    mmzLinks.value = '';
    closeModal(mmzModal);
});

// ---------- 작품 정보 ----------
function renderGenres() {
    genreChips.innerHTML = pfChips(PF_GENRES, selectedGenres, true);
}
genreChips.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-chip]');
    if (!chip) return;
    const g = chip.dataset.chip;
    if (selectedGenres.has(g)) selectedGenres.delete(g); else selectedGenres.add(g);
    renderGenres();
});
descInput.addEventListener('input', () => {
    document.getElementById('descCounter').textContent = `${descInput.value.length} / 2000`;
});
document.getElementById('makerList').innerHTML = MAKERS.map((m) => `<option value="${m}"></option>`).join('');

// ---------- 판매: 체크 해제 시 가격·상태 비활성화하고 값 비움 ----------
function renderSale() {
    const forSale = forSaleInput.checked;
    const hidden = forSale && priceHiddenInput.checked;
    if (!forSale) {
        salePriceInput.value = '';
        priceHiddenInput.checked = false;
        form.querySelector('input[name="saleState"][value="ON"]').checked = true;
    }
    if (hidden) salePriceInput.value = '';
    salePriceInput.disabled = !forSale || hidden;
    salePriceInput.placeholder = hidden ? '비공개' : '금액';
    document.getElementById('priceBox').classList.toggle('is-disabled', salePriceInput.disabled);
    form.querySelectorAll('input[name="saleState"]').forEach((r) => {
        r.disabled = !forSale;
        r.closest('.pf-option').classList.toggle('is-disabled', !forSale);
    });
    priceHiddenInput.disabled = !forSale;
    document.getElementById('priceHiddenLabel').classList.toggle('is-disabled', !forSale);
}
forSaleInput.addEventListener('change', renderSale);
priceHiddenInput.addEventListener('change', renderSale);

// ---------- 등록 ----------
form.addEventListener('submit', (e) => {
    e.preventDefault();
    const title = document.getElementById('title');
    if (!photos.length) return showMessage('사진을 1장 이상 넣어 주세요.', 'error');
    if (!title.value.trim()) {
        title.focus();
        return showMessage('작품명을 입력해 주세요.', 'error');
    }
    if (!selectedGenres.size) return showMessage('장르를 1개 이상 골라 주세요.', 'error');
    PortfolioApi.notConnected().catch((err) => showMessage(err.message, 'info'));
});

PortfolioApi.getMyProfile().then((me) => {
    // 모델러 정보 등록 전에 주소로 직접 들어온 경우 → 등록 화면으로 (작품 목록에서는 안내 대화상자로 먼저 막음)
    if (!me) {
        location.replace('/portfolio/me/edit');
        return;
    }
    document.getElementById('backLink').href = `/portfolio/modelers/${me.id}`;
    document.getElementById('cancelLink').href = `/portfolio/modelers/${me.id}`;
});
renderGenres();
renderPhotos();
renderSale();
