(function () {
    const STORAGE_KEY = 'distopia-theme';
    const systemDark = globalThis.matchMedia('(prefers-color-scheme: dark)');

    // theme choisi
    function readStored() {
        try {
            const value = localStorage.getItem(STORAGE_KEY);
            return value === 'light' || value === 'dark' ? value : null;
        } catch (e) {
            return null;
        }
    }

    function apply(theme) {
        document.documentElement.setAttribute('data-bs-theme', theme);

        const toggle = document.getElementById('themeToggle');
        if (!toggle) return;
        const dark = theme === 'dark';
        toggle.setAttribute('aria-label', dark ? 'Activer le thème clair' : 'Activer le thème sombre');
        const icon = toggle.querySelector('i');
        if (icon) icon.className = 'bi ' + (dark ? 'bi-sun' : 'bi-moon-stars');
    }

    apply(readStored() ?? (systemDark.matches ? 'dark' : 'light'));

    document.addEventListener('DOMContentLoaded', function () {
        const toggle = document.getElementById('themeToggle');
        if (!toggle) return;

        apply(document.documentElement.getAttribute('data-bs-theme'));

        toggle.addEventListener('click', function () {
            const next = document.documentElement.getAttribute('data-bs-theme') === 'dark' ? 'light' : 'dark';
            try {
                localStorage.setItem(STORAGE_KEY, next);
            } catch (e) {
                // stockage indisponible (navigation privée...)
            }
            apply(next);
        });
    });

    // choix système sans choix user
    systemDark.addEventListener('change', function (event) {
        if (readStored() === null) apply(event.matches ? 'dark' : 'light');
    });
})();