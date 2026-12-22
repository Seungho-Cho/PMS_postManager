document.querySelectorAll('.nav-dropdown-trigger').forEach((trigger) => {
    trigger.addEventListener('click', (event) => {
        event.stopPropagation();
        const dropdown = trigger.closest('.nav-dropdown');
        const wasOpen = dropdown.classList.contains('is-open');
        document.querySelectorAll('.nav-dropdown.is-open').forEach((d) => d.classList.remove('is-open'));
        if (!wasOpen) {
            dropdown.classList.add('is-open');
        }
    });
});

document.addEventListener('click', () => {
    document.querySelectorAll('.nav-dropdown.is-open').forEach((dropdown) => dropdown.classList.remove('is-open'));
});

const navToggleBtn = document.getElementById('navToggleBtn');
const navMenu = document.getElementById('navMenu');

if (navToggleBtn && navMenu) {
    navToggleBtn.addEventListener('click', (event) => {
        event.stopPropagation();
        const isOpen = navMenu.classList.toggle('is-open');
        navToggleBtn.setAttribute('aria-expanded', String(isOpen));
    });

    document.addEventListener('click', (event) => {
        if (!navMenu.contains(event.target) && event.target !== navToggleBtn) {
            navMenu.classList.remove('is-open');
            navToggleBtn.setAttribute('aria-expanded', 'false');
        }
    });
}

// 현재 화면의 메뉴 표시: 주소가 메뉴 href로 시작하는 것 중 가장 긴 것 (/portfolio/works/3 → 작품, /portfolio/me → 모델러)
const currentNavLink = [...document.querySelectorAll('.nav-menu > a.nav-link')]
    .filter((a) => {
        const href = a.getAttribute('href');
        return location.pathname === href || location.pathname.startsWith(`${href}/`);
    })
    .sort((a, b) => b.getAttribute('href').length - a.getAttribute('href').length)[0];
currentNavLink?.setAttribute('aria-current', 'page');
