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

    const pagination = document.getElementById('seancePagination');
    if (pagination) {
        pagination.addEventListener('click', function (event) {
            const link = event.target.closest('a.page-link');
            const modified = event.ctrlKey || event.metaKey || event.shiftKey || event.altKey;
            if (!link || event.button !== 0 || modified) return;
            event.preventDefault();
            globalThis.location.replace(link.href);
        });
    }
});