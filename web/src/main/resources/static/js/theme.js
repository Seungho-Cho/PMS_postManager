const themeToggleBtn = document.getElementById('themeToggleBtn');

// 토글은 "라이트 모드" 스위치: 라이트면 켜짐
const syncThemeToggle = () => {
    themeToggleBtn.setAttribute('aria-checked', String(document.documentElement.getAttribute('data-theme') === 'light'));
};

themeToggleBtn.addEventListener('click', () => {
    const next = document.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
    document.documentElement.setAttribute('data-theme', next);
    localStorage.setItem('theme', next);
    syncThemeToggle();
});

window.matchMedia('(prefers-color-scheme: light)').addEventListener('change', (event) => {
    if (localStorage.getItem('theme')) {
        return;
    }
    document.documentElement.setAttribute('data-theme', event.matches ? 'light' : 'dark');
    syncThemeToggle();
});

syncThemeToggle();
