// 모델러 정보 수정: 기본 정보/수상 경력/장르/연락처(공개 토글)/의뢰 설정(작업별 시작가)
const form = document.getElementById('profileForm');
const formMessage = document.getElementById('formMessage');
const avatarPreview = document.getElementById('avatarPreview');
const avatarInput = document.getElementById('avatarInput');
const nicknameInput = document.getElementById('nickname');
const bioInput = document.getElementById('bio');
const bioCounter = document.getElementById('bioCounter');
const awardList = document.getElementById('awardList');
const genreChips = document.getElementById('genreChips');
const contactList = document.getElementById('contactList');
const statusOptions = document.getElementById('statusOptions');
const priceOpenArea = document.getElementById('priceOpenArea');
const priceHiddenArea = document.getElementById('priceHiddenArea');
const priceList = document.getElementById('priceList');
const addPriceBtn = document.getElementById('addPriceBtn');

const state = {
    avatarUrl: null,
    avatarFile: null,   // 새로 고른 프로필 사진 (저장 시 정보 저장 후 업로드)
    awards: [],
    genres: new Set(),
    contacts: {},       // key -> { on, value }
    commissionStatus: 'OPEN',
    priceVisible: true,
    priceItems: [],     // { type, mode, amount }
};

// ---------- 기본 정보 ----------
function renderAvatar() {
    avatarPreview.innerHTML = pfAvatar(nicknameInput.value, state.avatarUrl, 'pf-avatar-lg');
}

function updateBioCounter() {
    bioCounter.textContent = `${bioInput.value.length} / 500`;
}

avatarInput.addEventListener('change', () => {
    const file = avatarInput.files[0];
    if (!file) return;
    if (file.size > 10 * 1024 * 1024) {
        showMessage('사진은 10MB까지 올릴 수 있어요.', 'error');
        avatarInput.value = '';
        return;
    }
    if (state.avatarUrl?.startsWith('blob:')) URL.revokeObjectURL(state.avatarUrl);
    state.avatarUrl = URL.createObjectURL(file); // 미리보기 (업로드는 저장할 때)
    state.avatarFile = file;
    renderAvatar();
});
bioInput.addEventListener('input', updateBioCounter);

// ---------- 수상 경력: 행 추가/삭제, 0개 가능 ----------
function renderAwards() {
    awardList.innerHTML = state.awards.map((a, i) => `
        <div class="pf-award-row" data-index="${i}">
            <input type="text" inputmode="numeric" class="pf-input" data-field="year" aria-label="연도" placeholder="연도" value="${escapeHtml(a.year)}">
            <input type="text" class="pf-input" data-field="contest" aria-label="대회명" placeholder="대회명 (예: [대회명] 2026)" value="${escapeHtml(a.contest)}">
            <input type="text" class="pf-input" data-field="prize" aria-label="수상 내역" placeholder="수상 내역 (예: AFV 부문 금상)" value="${escapeHtml(a.prize)}">
            <button type="button" class="pf-btn pf-btn-ghost pf-btn-icon" data-action="remove" aria-label="${escapeHtml(a.contest || '수상 경력')} 삭제">✕</button>
        </div>`).join('');
}

awardList.addEventListener('input', (e) => {
    const row = e.target.closest('[data-index]');
    if (row && e.target.dataset.field) state.awards[row.dataset.index][e.target.dataset.field] = e.target.value;
});
awardList.addEventListener('click', (e) => {
    if (e.target.dataset.action !== 'remove') return;
    state.awards.splice(Number(e.target.closest('[data-index]').dataset.index), 1);
    renderAwards();
});
document.getElementById('addAwardBtn').addEventListener('click', () => {
    state.awards.push({ year: '', contest: '', prize: '' });
    renderAwards();
    awardList.lastElementChild.querySelector('input').focus();
});

// ---------- 장르: 다중 선택 ----------
function renderGenres() {
    genreChips.innerHTML = pfChips(PF_GENRES, state.genres, true);
}

genreChips.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-chip]');
    if (!chip) return;
    const g = chip.dataset.chip;
    if (state.genres.has(g)) state.genres.delete(g); else state.genres.add(g);
    renderGenres();
});

// ---------- 연락처: 공개를 끄면 입력칸 비활성 + 값 삭제, 디스코드는 로그인 계정 값 고정 ----------
function renderContacts() {
    contactList.innerHTML = PF_CONTACT_DEFS.map((d) => {
        const c = state.contacts[d.key];
        const id = `contact-${d.key}`;
        const input = d.locked
            ? `<input id="${id}" type="text" class="pf-input" value="${c.on ? escapeHtml(c.value) : ''}" placeholder="${c.on ? '' : '비공개'}" readonly ${c.on ? '' : 'disabled'} aria-describedby="discordHint">`
            : `<input id="${id}" type="${d.type}" class="pf-input" data-key="${d.key}" value="${escapeHtml(c.value)}" placeholder="${c.on ? escapeHtml(d.placeholder) : '비공개'}" ${c.on ? '' : 'disabled'}>`;
        return `
            <div class="pf-contact-row ${c.on ? '' : 'is-off'}">
                <label for="${id}">${escapeHtml(d.label)}</label>
                ${input}
                <label class="pf-option is-plain"><input type="checkbox" data-toggle="${d.key}" ${c.on ? 'checked' : ''} aria-label="${escapeHtml(d.label)} 공개">공개</label>
            </div>`;
    }).join('');
}

contactList.addEventListener('input', (e) => {
    const key = e.target.dataset.key;
    if (key) state.contacts[key].value = e.target.value;
});
contactList.addEventListener('change', (e) => {
    const key = e.target.dataset.toggle;
    if (!key) return;
    const c = state.contacts[key];
    c.on = e.target.checked;
    const def = PF_CONTACT_DEFS.find((d) => d.key === key);
    if (!c.on && !def.locked) c.value = ''; // 끄면 값 삭제
    renderContacts();
});

// ---------- 의뢰 설정 ----------
function renderStatusOptions() {
    statusOptions.innerHTML = Object.entries(PF_COMMISSION_STATUS).map(([value, s]) => `
        <label class="pf-option"><input type="radio" name="commissionStatus" value="${value}" ${state.commissionStatus === value ? 'checked' : ''}>${value === 'CLOSED' ? '의뢰 안 받음 (전시만)' : s.label}</label>`).join('');
}

function renderPriceVisibility() {
    form.querySelectorAll('input[name="priceVisible"]').forEach((r) => { r.checked = (r.value === 'true') === state.priceVisible; });
    priceOpenArea.hidden = !state.priceVisible;
    priceHiddenArea.hidden = state.priceVisible;
}

// 작업 유형은 중복 선택 불가, 금액 외 표시 방식이면 금액칸 비활성·삭제
function renderPrices() {
    const used = state.priceItems.map((p) => p.type);
    priceList.innerHTML = state.priceItems.map((p, i) => {
        const isAmount = p.mode === 'AMOUNT';
        const typeOptions = PF_WORK_TYPES.map((t) => `<option value="${t}" ${t === p.type ? 'selected' : ''} ${t !== p.type && used.includes(t) ? 'disabled' : ''}>${t}</option>`).join('');
        const modeOptions = PF_PRICE_MODES.map((m) => `<option value="${m.value}" ${m.value === p.mode ? 'selected' : ''}>${m.label}</option>`).join('');
        const placeholder = isAmount ? '금액' : (p.mode === 'QUOTE' ? '상담 후 견적' : `${pfPriceItemText(p)} 로 표시`);
        return `
            <div class="pf-price-edit-row" data-index="${i}">
                <select class="pf-select" data-field="type" aria-label="${i + 1}번 작업 유형">${typeOptions}</select>
                <select class="pf-select" data-field="mode" aria-label="${i + 1}번 가격 표시 방식">${modeOptions}</select>
                <input type="number" min="0" step="1000" class="pf-input" data-field="amount" aria-label="${i + 1}번 시작가" placeholder="${placeholder}" value="${isAmount && p.amount ? p.amount : ''}" ${isAmount ? '' : 'disabled'}>
                <button type="button" class="pf-btn pf-btn-ghost pf-btn-icon" data-action="remove" aria-label="${i + 1}번 작업 유형 삭제" ${state.priceItems.length <= 1 ? 'disabled' : ''}>✕</button>
            </div>`;
    }).join('');
    addPriceBtn.disabled = used.length >= PF_WORK_TYPES.length;
}

statusOptions.addEventListener('change', (e) => { state.commissionStatus = e.target.value; });
form.querySelectorAll('input[name="priceVisible"]').forEach((r) => r.addEventListener('change', () => {
    state.priceVisible = r.value === 'true';
    renderPriceVisibility();
}));
priceList.addEventListener('change', (e) => {
    const row = e.target.closest('[data-index]');
    const field = e.target.dataset.field;
    if (!row || !field) return;
    const item = state.priceItems[row.dataset.index];
    if (field === 'amount') {
        item.amount = e.target.value ? Number(e.target.value) : null;
        return;
    }
    item[field] = e.target.value;
    if (field === 'mode') item.amount = null; // 방식 바꾸면 금액 삭제
    renderPrices();
});
priceList.addEventListener('click', (e) => {
    if (e.target.dataset.action !== 'remove') return;
    state.priceItems.splice(Number(e.target.closest('[data-index]').dataset.index), 1);
    renderPrices();
});
addPriceBtn.addEventListener('click', () => {
    const free = PF_WORK_TYPES.find((t) => !state.priceItems.some((p) => p.type === t));
    if (!free) return;
    state.priceItems.push({ type: free, mode: 'AMOUNT', amount: null });
    renderPrices();
});

// ---------- 저장 ----------
function showMessage(text, type) {
    formMessage.textContent = text;
    formMessage.className = `pf-form-message is-${type}`;
}

let isNew = false; // 등록 전이면 POST, 등록 후면 PUT

form.addEventListener('submit', (e) => {
    e.preventDefault();
    if (!nicknameInput.value.trim()) {
        showMessage('모델러 닉네임을 입력해 주세요.', 'error');
        nicknameInput.focus();
        return;
    }
    const submitBtn = document.getElementById('submitBtn');
    submitBtn.disabled = true;
    showMessage('저장하는 중이에요…', 'info');
    PortfolioApi.saveMyProfile({
        nickname: nicknameInput.value.trim(),
        bio: bioInput.value,
        genres: state.genres,
        awards: state.awards,
        contacts: state.contacts,
        commissionStatus: state.commissionStatus,
        priceVisible: state.priceVisible,
        priceItems: state.priceItems,
        visibility: form.querySelector('input[name="visibility"]:checked').value,
    }, isNew)
        // 사진은 모델러 정보가 있어야 올릴 수 있으므로 정보 저장 후 업로드
        .then((saved) => {
            isNew = false; // 정보는 저장됨 → 사진 업로드가 실패해 다시 저장해도 등록(POST)이 아니라 수정(PUT)
            return state.avatarFile ? PortfolioApi.uploadMyAvatar(state.avatarFile) : saved;
        })
        .then((saved) => { location.href = `/portfolio/modelers/${saved.id}`; })
        .catch((err) => {
            showMessage(err.message, 'error');
            submitBtn.disabled = false;
        });
});

// ---------- 초기 로드 ----------
// 등록 전(본인 모델러 정보 없음)이면 같은 화면을 '등록' 모드로: 빈 양식 + Discord 닉네임 미리 채움
function emptyProfile() {
    const discordNickname = document.getElementById('page').dataset.discordNickname || '';
    return {
        nickname: discordNickname, bio: '', avatarUrl: null, awards: [], genres: [],
        contacts: { discord: discordNickname }, commissionStatus: 'OPEN', priceVisible: true, priceItems: [], visibility: 'PUBLIC',
    };
}

function applyRegisterMode() {
    document.title = '모델러 정보 등록 · 회원 포트폴리오';
    document.getElementById('pageTitle').textContent = '모델러 정보 등록';
    document.getElementById('submitBtn').textContent = '등록하기';
    const back = document.getElementById('backLink');
    back.textContent = '← 모델러 목록';
}

PortfolioApi.getMyProfile()
    .then((found) => {
        const me = found || emptyProfile();
        if (found) {
            document.getElementById('backLink').href = `/portfolio/modelers/${me.id}`;
            document.getElementById('cancelLink').href = `/portfolio/modelers/${me.id}`;
        } else {
            isNew = true;
            applyRegisterMode();
        }
        nicknameInput.value = me.nickname;
        bioInput.value = me.bio || '';
        state.avatarUrl = me.avatarUrl;
        state.awards = me.awards;
        state.genres = new Set(me.genres);
        PF_CONTACT_DEFS.forEach((d) => {
            const value = me.contacts[d.key] || '';
            state.contacts[d.key] = { on: !!value, value };
        });
        state.commissionStatus = me.commissionStatus;
        state.priceVisible = me.priceVisible;
        state.priceItems = me.priceItems.length ? me.priceItems : [{ type: PF_WORK_TYPES[0], mode: 'AMOUNT', amount: null }];

        renderAvatar();
        updateBioCounter();
        renderAwards();
        renderGenres();
        renderContacts();
        renderStatusOptions();
        renderPriceVisibility();
        renderPrices();
        form.querySelector(`input[name="visibility"][value="${me.visibility || 'PUBLIC'}"]`).checked = true;
    })
    .catch((err) => showMessage(err.message, 'error'));
