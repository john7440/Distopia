/*
 * Modales de l'administration :
 * - choix des cinémas d'un film : filtre, compteur, tout cocher / tout décocher
 * - infobulles des textes d'aide
 */
document.addEventListener('DOMContentLoaded', function () {

    // ----- infobulles d'aide (survol ou focus clavier) -----
    document.querySelectorAll('[data-bs-toggle="tooltip"]').forEach(function (el) {
        bootstrap.Tooltip.getOrCreateInstance(el);
    });

    function normalize(text) {
        return (text || '')
            .normalize('NFD').replace(/\p{Diacritic}/gu, '')
            .toLowerCase()
            .trim();
    }

    document.querySelectorAll('[data-cinema-checklist]').forEach(function (checklist) {
        const filter = checklist.querySelector('[data-checklist-filter]');
        const count = checklist.querySelector('[data-checklist-count]');
        const empty = checklist.querySelector('[data-checklist-empty]');
        const options = Array.from(checklist.querySelectorAll('.cinema-option'));

        function boxes(visibleOnly) {
            return options
                .filter(function (option) { return !visibleOnly || !option.hidden; })
                .map(function (option) { return option.querySelector('input[type="checkbox"]'); });
        }

        function updateCount() {
            count.textContent = boxes(false).filter(function (box) { return box.checked; }).length;
        }

        function applyFilter() {
            const query = normalize(filter.value);
            let visible = 0;
            options.forEach(function (option) {
                const match = normalize(option.dataset.search).includes(query);
                option.hidden = !match;
                if (match) visible++;
            });
            empty.hidden = visible > 0;
        }

        // les boutons n'agissent que sur les cinémas visibles après filtrage
        checklist.querySelector('[data-checklist-all]').addEventListener('click', function () {
            boxes(true).forEach(function (box) { box.checked = true; });
            updateCount();
        });
        checklist.querySelector('[data-checklist-none]').addEventListener('click', function () {
            boxes(true).forEach(function (box) { box.checked = false; });
            updateCount();
        });

        // Entrée dans le filtre ne doit pas envoyer le formulaire
        filter.addEventListener('keydown', function (event) {
            if (event.key === 'Enter') event.preventDefault();
        });
        filter.addEventListener('input', applyFilter);
        checklist.addEventListener('change', updateCount);

        // à la fermeture de la modale, le filtre est vidé
        const modal = checklist.closest('.modal');
        if (modal) {
            modal.addEventListener('hidden.bs.modal', function () {
                filter.value = '';
                applyFilter();
            });
        }

        updateCount();
    });
});
