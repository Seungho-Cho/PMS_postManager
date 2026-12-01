// 작품 등록: 사진 목록(업로드/디스코드/MMZ → 한 목록, 순서 끌기·키보드 이동, 대표 지정, 삭제) + 작품 정보 + 공개/판매
const MAX_PHOTOS = 30;
const MAX_FILE_BYTES = 10 * 1024 * 1024;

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
// 모달은 겹칠 수 있다 (MMZ 모달 위 설치 가이드): 연 버튼은 모달마다 따로 기억, 스크롤 잠금은 열린 모달이 없을 때만 해제
const modalOpeners = new Map();
function openModal(modal) {
    modalOpeners.set(modal, document.activeElement);
    modal.hidden = false;
    document.body.classList.add('pf-modal-open'); // 뒤 페이지 스크롤 잠금
    modal.querySelector('[data-close]').focus();
}
function closeModal(modal) {
    modal.hidden = true;
    if (!document.querySelector('.preview-modal-backdrop:not([hidden])')) {
        document.body.classList.remove('pf-modal-open');
    }
    modalOpeners.get(modal)?.focus(); // 연 버튼으로 포커스 복귀
    modalOpeners.delete(modal);
}
document.querySelectorAll('.preview-modal-backdrop').forEach((modal) => {
    modal.addEventListener('click', (e) => {
        if (e.target === modal || e.target.closest('[data-close]')) closeModal(modal);
    });
    modal.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeModal(modal); });
});

// ---------- 디스코드에서 가져오기: 작품 포럼의 내 글 → 사진 고르기 (원본은 등록 시 서버가 내려받음) ----------
const discordModal = document.getElementById('discordModal');
const discordStep1 = document.getElementById('discordStep1');
const discordStep2 = document.getElementById('discordStep2');
const discordPostList = document.getElementById('discordPostList');
const discordPhotoGrid = document.getElementById('discordPhotoGrid');
const discordNextBtn = document.getElementById('discordNextBtn');
const discordAddBtn = document.getElementById('discordAddBtn');
const discordLink = document.getElementById('discordLink');
let discordPosts = [];
let discordSelected = null; // 목록에서 고른 글
let discordDetail = null; // 사진을 불러온 글 { id, title, photos }
let discordChecked = [];
let discordRequest = 0; // 늦게 도착한 이전 응답 무시용

function discordNotice(container, text) {
    container.innerHTML = `<p class="pf-empty">${escapeHtml(text)}</p>`;
}

function renderDiscordPosts() {
    if (!discordPosts.length) {
        discordNotice(discordPostList, '#작업/완성사진에 내가 쓴 글이 없어요.');
    } else {
        discordPostList.innerHTML = discordPosts.map((p) => `
            <button type="button" class="pf-post-option" role="option" data-post="${escapeHtml(p.id)}" aria-selected="${p.id === discordSelected?.id}">
                <span class="pf-post-text"><strong>${escapeHtml(p.title)}</strong><span>${escapeHtml([...p.tags, new Date(p.createdAt).toLocaleDateString('ko-KR')].join(' · '))}</span></span>
            </button>`).join('');
    }
    discordNextBtn.disabled = !discordSelected;
}

function renderDiscordPhotos() {
    const count = discordChecked.filter(Boolean).length;
    document.getElementById('discordCheckedCount').textContent = `${count}장 선택`;
    discordPhotoGrid.innerHTML = discordDetail.photos.length
        ? discordDetail.photos.map((p, i) => `
            <button type="button" class="pf-pick" data-pick="${i}" aria-pressed="${discordChecked[i]}" aria-label="사진 ${i + 1} ${discordChecked[i] ? '선택됨' : '선택 안 됨'}">${pfImg(p.thumbUrl, '')}</button>`).join('')
        : '<p class="pf-empty">이 글에는 사진이 없어요.</p>';
    discordAddBtn.textContent = `${count}장 넣기`;
    discordAddBtn.disabled = count === 0;
}

function showDiscordStep(step) {
    discordStep1.hidden = step !== 1;
    discordStep2.hidden = step !== 2;
    discordNextBtn.hidden = step !== 1;
    discordAddBtn.hidden = step !== 2;
}

function loadDiscordPhotos(threadId, title) {
    const request = ++discordRequest;
    discordDetail = null;
    showDiscordStep(2);
    document.getElementById('discordSelTitle').textContent = title || '';
    document.getElementById('discordCheckedCount').textContent = '';
    discordAddBtn.textContent = '사진 넣기';
    discordAddBtn.disabled = true;
    discordNotice(discordPhotoGrid, '사진을 불러오는 중이에요…');
    PortfolioApi.getMyDiscordPost(threadId).then((detail) => {
        if (request !== discordRequest) return;
        discordDetail = detail;
        discordChecked = detail.photos.map(() => true);
        document.getElementById('discordSelTitle').textContent = detail.title;
        renderDiscordPhotos();
    }).catch((e) => {
        if (request === discordRequest) discordNotice(discordPhotoGrid, e.message);
    });
}

document.getElementById('openDiscordBtn').addEventListener('click', () => {
    const request = ++discordRequest;
    discordPosts = [];
    discordSelected = null;
    discordLink.value = '';
    discordNextBtn.disabled = true;
    discordNotice(discordPostList, '내 글을 불러오는 중이에요…');
    showDiscordStep(1);
    openModal(discordModal);
    PortfolioApi.listMyDiscordPosts().then((posts) => {
        if (request !== discordRequest) return;
        discordPosts = posts;
        discordSelected = posts[0] || null;
        renderDiscordPosts();
    }).catch((e) => {
        if (request === discordRequest) discordNotice(discordPostList, e.message);
    });
});
discordPostList.addEventListener('click', (e) => {
    const option = e.target.closest('[data-post]');
    if (!option) return;
    discordSelected = discordPosts.find((p) => p.id === option.dataset.post);
    renderDiscordPosts();
});
// 글 링크: https://discord.com/channels/{서버}/{글}[/{메시지}] → 글 ID. 내 글인지는 서버가 확인
document.getElementById('discordFindBtn').addEventListener('click', () => {
    const match = discordLink.value.trim().match(/\/channels\/\d+\/(\d+)/);
    if (!match) {
        discordNotice(discordPostList, '디스코드 글 링크 형식이 아니에요. 글에서 "링크 복사하기"로 복사해 주세요.');
        return;
    }
    loadDiscordPhotos(match[1]);
});
discordNextBtn.addEventListener('click', () => loadDiscordPhotos(discordSelected.id, discordSelected.title));
document.getElementById('discordBackBtn').addEventListener('click', () => {
    ++discordRequest;
    showDiscordStep(1);
    renderDiscordPosts();
});
discordPhotoGrid.addEventListener('click', (e) => {
    const pick = e.target.closest('[data-pick]');
    if (!pick) return;
    const i = Number(pick.dataset.pick);
    discordChecked[i] = !discordChecked[i];
    renderDiscordPhotos();
});
discordAddBtn.addEventListener('click', () => {
    addPhotos(discordDetail.photos.filter((_, i) => discordChecked[i])
        .map((p) => ({ source: 'DISCORD', url: p.thumbUrl, remoteUrl: p.url })));
    closeModal(discordModal);
});

// ---------- MMZ에서 가져오기 (링크 검사는 서버가 등록 시점에) ----------
const mmzModal = document.getElementById('mmzModal');
const mmzLinks = document.getElementById('mmzLinks');
const mmzStatus = document.getElementById('mmzStatus');
const mmzAddBtn = document.getElementById('mmzAddBtn');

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
// ---------- "mmz 링크 복사" 설치 가이드 ----------
const guideModal = document.getElementById('mmzGuideModal');
const bookmarklet = document.getElementById('mmzBookmarklet');
const copyBookmarkletBtn = document.getElementById('copyBookmarkletBtn');
const hasBookmarklet = typeof MMZ_BOOKMARKLET === 'string' && MMZ_BOOKMARKLET.startsWith('javascript:');

document.getElementById('openGuideBtn').addEventListener('click', () => openModal(guideModal));

// 끌어다 놓으면 북마크로 설치되도록 href에 코드를 넣는다. 이 화면에서 클릭하면 실행하지 않고 안내만
if (hasBookmarklet) {
    bookmarklet.href = MMZ_BOOKMARKLET;
} else {
    bookmarklet.classList.add('is-pending');
    bookmarklet.lastChild.textContent = ' mmz 링크 복사 (준비 중)';
}
bookmarklet.addEventListener('click', (e) => {
    e.preventDefault();
    window.alert('이 버튼은 클릭하는 게 아니라, 마우스로 꾹 눌러서 위쪽 북마크바까지 끌어다 놓는 거예요.\n\n'
        + '설치한 뒤에는 mmz 작품 게시물에서 북마크바의 "mmz 링크 복사"를 누르세요.');
});

const altToggle = document.getElementById('guideAltToggle');
altToggle.addEventListener('click', () => {
    const body = document.getElementById('guideAltBody');
    body.hidden = !body.hidden;
    altToggle.setAttribute('aria-expanded', String(!body.hidden));
    document.getElementById('guideAltSign').textContent = body.hidden ? '＋' : '－';
});

// 끌어다 놓기가 안 될 때: 설치 코드를 복사해 북마크 주소 칸에 붙여넣게 한다
copyBookmarkletBtn.disabled = !hasBookmarklet;
copyBookmarkletBtn.addEventListener('click', async () => {
    try {
        await navigator.clipboard.writeText(MMZ_BOOKMARKLET);
    } catch (e) {
        const t = document.createElement('textarea'); // 클립보드 API가 막힌 환경 대비
        t.value = MMZ_BOOKMARKLET;
        document.body.appendChild(t);
        t.select();
        document.execCommand('copy');
        t.remove();
    }
    copyBookmarkletBtn.textContent = '✓ 복사했어요';
    copyBookmarkletBtn.classList.add('is-copied');
    setTimeout(() => {
        copyBookmarkletBtn.textContent = '설치 코드 복사';
        copyBookmarkletBtn.classList.remove('is-copied');
    }, 2500);
});
mmzAddBtn.addEventListener('click', () => {
    addPhotos(parseMmzLinks().map((url) => ({ source: 'MMZ', url, remoteUrl: url }))); // 서버가 원본을 내려받아 저장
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

// ---------- 관련 링크: 행 추가/삭제 (주소가 빈 행은 저장하지 않음) ----------
const linkList = document.getElementById('linkList');
const addLinkBtn = document.getElementById('addLinkBtn');
let links = [{ url: '', title: '' }];

function renderLinks() {
    linkList.innerHTML = links.map((l, i) => `
        <div class="pf-link-row" data-index="${i}">
            <input type="url" class="pf-input" data-field="url" aria-label="링크 주소" placeholder="https://" maxlength="500" pattern="https?://\\S+" value="${escapeHtml(l.url)}">
            <input type="text" class="pf-input" data-field="title" aria-label="링크 제목" placeholder="제목 (예: 작업기 1편)" maxlength="100" value="${escapeHtml(l.title)}">
            <button type="button" class="pf-btn pf-btn-ghost pf-btn-icon" data-action="remove" aria-label="링크 삭제">✕</button>
        </div>`).join('');
    addLinkBtn.hidden = links.length >= PF_MAX_WORK_LINKS;
}
linkList.addEventListener('input', (e) => {
    const row = e.target.closest('[data-index]');
    if (row && e.target.dataset.field) links[row.dataset.index][e.target.dataset.field] = e.target.value;
});
linkList.addEventListener('click', (e) => {
    if (e.target.dataset.action !== 'remove') return;
    links.splice(Number(e.target.closest('[data-index]').dataset.index), 1);
    renderLinks();
});
addLinkBtn.addEventListener('click', () => {
    links.push({ url: '', title: '' });
    renderLinks();
    linkList.lastElementChild.querySelector('input').focus();
});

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

// ---------- 등록 / 수정 ----------
const workId = document.getElementById('page').dataset.workId || null; // 있으면 수정 모드
const submitBtn = document.getElementById('submitBtn');
const deleteBtn = document.getElementById('deleteBtn');
const fieldValue = (id) => document.getElementById(id).value;

function collectForm() {
    const forSale = forSaleInput.checked;
    return {
        title: fieldValue('title').trim(),
        genres: selectedGenres,
        scale: fieldValue('scale'),
        maker: fieldValue('maker'),
        kitName: fieldValue('kitName'),
        completedAt: fieldValue('completedAt'),
        workPeriod: fieldValue('workPeriod'),
        description: descInput.value,
        visibility: form.querySelector('input[name="visibility"]:checked').value,
        saleStatus: forSale ? form.querySelector('input[name="saleState"]:checked').value : 'NONE',
        salePrice: forSale && salePriceInput.value ? Number(salePriceInput.value) : null,
        priceHidden: forSale && priceHiddenInput.checked,
        links: links
            .map((l) => ({ url: l.url.trim(), title: l.title.trim() }))
            .filter((l) => l.url),
    };
}

form.addEventListener('submit', (e) => {
    e.preventDefault();
    const title = document.getElementById('title');
    if (!photos.length) return showMessage('사진을 1장 이상 넣어 주세요.', 'error');
    if (!title.value.trim()) {
        title.focus();
        return showMessage('작품명을 입력해 주세요.', 'error');
    }
    if (!selectedGenres.size) return showMessage('장르를 1개 이상 골라 주세요.', 'error');
    const badLink = linkList.querySelector('input[data-field="url"]:invalid');
    if (badLink) {
        badLink.focus();
        return showMessage('관련 링크는 http:// 또는 https://로 시작하는 주소로 넣어 주세요.', 'error');
    }

    submitBtn.disabled = true;
    showMessage(`사진 ${photos.length}장을 올리는 중이에요… 잠시만 기다려 주세요.`, 'info');
    const coverIndex = Math.max(0, photos.findIndex((p) => p.id === coverId));
    PortfolioApi.saveWork(workId, collectForm(), photos, coverIndex)
        .then((saved) => { location.href = `/portfolio/works/${saved.id}`; })
        .catch((err) => {
            showMessage(err.message, 'error');
            submitBtn.disabled = false;
        });
});

deleteBtn.addEventListener('click', () => {
    if (!window.confirm('이 작품을 삭제할까요? 사진도 함께 지워지고 되돌릴 수 없어요.')) return;
    deleteBtn.disabled = true;
    PortfolioApi.deleteWork(workId)
        .then(() => { location.href = document.getElementById('cancelLink').href; })
        .catch((err) => {
            showMessage(err.message, 'error');
            deleteBtn.disabled = false;
        });
});

// 수정 모드: 기존 작품을 불러와 채운다 (기존 사진은 existingId로 유지, 새 사진만 업로드)
function fillForm(work) {
    document.title = '작품 수정 · 회원 포트폴리오';
    document.getElementById('pageTitle').textContent = '작품 수정';
    submitBtn.textContent = '수정하기';
    deleteBtn.hidden = false;
    ['title', 'scale', 'maker', 'kitName', 'completedAt', 'workPeriod'].forEach((id) => {
        document.getElementById(id).value = work[id] || '';
    });
    descInput.value = work.description || '';
    descInput.dispatchEvent(new Event('input'));
    work.genres.forEach((g) => selectedGenres.add(g));
    form.querySelector(`input[name="visibility"][value="${work.visibility}"]`).checked = true;
    forSaleInput.checked = work.saleStatus !== 'NONE';
    if (forSaleInput.checked) {
        form.querySelector(`input[name="saleState"][value="${work.saleStatus}"]`).checked = true;
        priceHiddenInput.checked = work.priceHidden;
    }
    photos = work.photoItems.map((p) => ({ id: nextPhotoId++, existingId: p.id, url: p.thumbUrl }));
    coverId = photos[work.coverIndex]?.id ?? null;
    links = work.links.length ? work.links.map((l) => ({ url: l.url, title: l.title || '' })) : [{ url: '', title: '' }];
    renderLinks();
    renderGenres();
    renderPhotos();
    renderSale();
    if (forSaleInput.checked && work.salePrice != null) salePriceInput.value = work.salePrice;
}

PortfolioApi.getMyProfile().then((me) => {
    // 모델러 정보 등록 전에 주소로 직접 들어온 경우 → 등록 화면으로 (작품 목록에서는 안내 대화상자로 먼저 막음)
    if (!me) {
        location.replace('/portfolio/me/edit');
        return;
    }
    document.getElementById('backLink').href = `/portfolio/modelers/${me.id}`;
    document.getElementById('cancelLink').href = `/portfolio/modelers/${me.id}`;
    if (!workId) return;
    PortfolioApi.getWork(workId)
        .then((work) => {
            if (!work.mine) throw new Error('내 작품만 수정할 수 있어요.');
            fillForm(work);
        })
        .catch((err) => {
            showMessage(err.message, 'error');
            submitBtn.disabled = true;
        });
});
renderGenres();
renderPhotos();
renderSale();
renderLinks();
