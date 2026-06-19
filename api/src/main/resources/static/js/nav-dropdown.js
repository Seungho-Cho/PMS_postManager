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
const navbarCollapse = document.getElementById('navbarCollapse');

if (navToggleBtn && navbarCollapse) {
    navToggleBtn.addEventListener('click', (event) => {
        event.stopPropagation();
        const isOpen = navbarCollapse.classList.toggle('is-open');
        navToggleBtn.setAttribute('aria-expanded', String(isOpen));
    });

    document.addEventListener('click', (event) => {
        if (!navbarCollapse.contains(event.target) && event.target !== navToggleBtn) {
            navbarCollapse.classList.remove('is-open');
            navToggleBtn.setAttribute('aria-expanded', 'false');
        }
    });
}