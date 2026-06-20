const API_BASE = '/api/posts';

const postGrid = document.getElementById('postGrid');
const errorBanner = document.getElementById('errorBanner');

const failureLogModal = document.getElementById('failureLogModal');
const failureLogCloseBtn = document.getElementById('failureLogCloseBtn');
const failureLogBody = document.getElementById('failureLogBody');

function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text ?? '';
    return div.innerHTML;
}

function showError(message) {
    errorBanner.textContent = message;
    errorBanner.style.display = 'block';
}

function formatDateTime(isoString) {
    const [date, time] = isoString.split('T');
    return `${date} ${time.slice(0, 5)}`;
}

const STATUS_LABELS = {
    DRAFT: '임시저장',
    SCHEDULED: '예약됨',
    POSTED: '포스팅 완료',
    FAILED: '포스팅 실패',
};

function renderStatusBadge(post) {
    const label = STATUS_LABELS[post.status] ?? post.status;
    if (post.status === 'FAILED') {
        return `<button type="button" class="post-status post-status-failed post-status-btn" data-id="${post.id}">⚠ ${label}</button>`;
    }
    return `<span class="post-status post-status-${post.status.toLowerCase()}">${label}</span>`;
}

function renderPlatformLink(platformClass, label, iconSlug, url) {
    const iconClass = iconSlug === 'x' ? 'platform-link-icon icon-x-logo' : 'platform-link-icon';
    const icon = `<img src="https://cdn.simpleicons.org/${iconSlug}" class="${iconClass}" alt="">`;
    if (!url) {
        return `<span class="platform-link platform-link-${platformClass} is-disabled" title="아직 발행되지 않았습니다">${icon}</span>`;
    }
    return `<a class="platform-link platform-link-${platformClass}" href="${escapeHtml(url)}" target="_blank" rel="noopener noreferrer" title="${label}에서 보기">${icon}</a>`;
}

function renderPlatformLinks(post) {
    return `
        <span class="platform-links">
            ${renderPlatformLink('instagram', 'Instagram', 'instagram', post.instagramPostUrl)}
            ${renderPlatformLink('x', 'X', 'x', post.xPostUrl)}
        </span>
    `;
}

function renderGrid(posts) {
    postGrid.innerHTML = '';
    posts.forEach((post) => {
        const row = document.createElement('div');
        row.className = 'post-row';
        row.dataset.id = post.id;

        const thumbnailUrl = post.photos[0]?.thumbnailUrl;
        const thumbHtml = thumbnailUrl
            ? `<img src="${escapeHtml(thumbnailUrl)}" alt="">`
            : `<span class="post-card-thumb-empty">No Photo</span>`;

        row.innerHTML = `
            <div class="post-row-link" data-href="/posts/${post.id}">
                <div class="post-row-thumb">${thumbHtml}</div>
                <div class="post-row-info">
                    <h3 class="post-row-title">${escapeHtml(post.title) || '(제목 없음)'}</h3>
                    <span class="post-row-author">
                        ${post.authorDiscordIcon ? `<img class="post-row-avatar" src="${escapeHtml(post.authorDiscordIcon)}" alt="">` : '<span class="post-row-avatar"></span>'}
                        ${escapeHtml(post.authorDiscordNickname)}
                    </span>
                </div>
                ${renderPlatformLinks(post)}
                <div class="post-row-meta">
                    ${renderStatusBadge(post)}
                    <span class="post-row-time">${escapeHtml(formatDateTime(post.updatedAt))}</span>
                </div>
            </div>
        `;
        postGrid.appendChild(row);
    });
}

async function loadPosts() {
    const res = await fetch(API_BASE);
    if (!res.ok) {
        showError('포스트 목록을 불러오지 못했습니다.');
        return;
    }
    renderGrid(await res.json());
}

function renderFailureLogs(logs) {
    if (logs.length === 0) {
        failureLogBody.innerHTML = '<p class="failure-log-empty">남은 에러 로그가 없습니다.</p>';
        return;
    }
    failureLogBody.innerHTML = logs.map((entry) => `
        <div class="failure-log-item">
            <div class="failure-log-item-header">
                <span class="failure-log-source">${escapeHtml(entry.source)}</span>
                <span class="failure-log-time">${escapeHtml(formatDateTime(entry.createdAt))}</span>
            </div>
            <div class="failure-log-message">${escapeHtml(entry.message)}</div>
            ${entry.detail ? `<pre class="failure-log-detail">${escapeHtml(entry.detail)}</pre>` : ''}
        </div>
    `).join('');
}

async function openFailureLogModal(postId) {
    failureLogModal.hidden = false;
    failureLogBody.innerHTML = '<p class="failure-log-empty">불러오는 중...</p>';

    const res = await fetch(`${API_BASE}/${postId}/logs`);
    if (!res.ok) {
        failureLogBody.innerHTML = '<p class="failure-log-empty">에러 로그를 불러오지 못했습니다.</p>';
        return;
    }
    renderFailureLogs(await res.json());
}

function closeFailureLogModal() {
    failureLogModal.hidden = true;
}

function handleGridClick(event) {
    const statusBtn = event.target.closest('.post-status-btn');
    if (statusBtn) {
        openFailureLogModal(statusBtn.dataset.id);
        return;
    }

    if (event.target.closest('.platform-link')) {
        return;
    }

    const row = event.target.closest('.post-row-link');
    if (row) {
        window.location.href = row.dataset.href;
    }
}

postGrid.addEventListener('click', handleGridClick);
failureLogCloseBtn.addEventListener('click', closeFailureLogModal);
failureLogModal.addEventListener('click', (event) => {
    if (event.target === failureLogModal) {
        closeFailureLogModal();
    }
});

loadPosts();
