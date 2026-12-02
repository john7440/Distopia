document.addEventListener('DOMContentLoaded', function () {

    const backButton = document.getElementById('backButton');
    if (backButton) {
        backButton.addEventListener('click', function (event) {
            if (globalThis.history.length > 1) {
                event.preventDefault();
                globalThis.history.back();
            }
        });
    }

    const days = document.getElementById('seanceDays');
    if (days) {
        const list = days.querySelector('.seance-days-list');
        const active = days.querySelector('.seance-day.active');

        if (list && active) {
            list.scrollLeft = active.offsetLeft - (list.clientWidth - active.offsetWidth) / 2;
        }

        days.addEventListener('click', function (event) {
            const link = event.target.closest('a.seance-day');
            const modified = event.ctrlKey || event.metaKey || event.shiftKey || event.altKey;
            if (!link || event.button !== 0 || modified) return;
            event.preventDefault();
            globalThis.location.replace(link.href);
        });
    }

    const filters = document.getElementById('seanceFilters');
    if (filters) {
        filters.addEventListener('change', function (event) {
            if (event.target.tagName !== 'SELECT') return;
            const url = new URL(filters.action);
            new FormData(filters).forEach(function (value, key) {
                url.searchParams.set(key, value);
            });
            url.hash = 'seances';
            globalThis.location.replace(url);
        });
    }
});
