document.addEventListener('DOMContentLoaded', function () {
    const modal = document.getElementById('modalAddCinema');
    const title = document.getElementById('cinemaModalTitle');
    const icon = document.getElementById('cinemaModalIcon');
    const submitLabel = document.getElementById('cinemaSubmitLabel');
    const submitIcon = document.getElementById('cinemaSubmitIcon');
    const eyebrow = document.getElementById('cinemaModalEyebrow');
    const subtitle = document.getElementById('cinemaModalSubtitle');

    if (!modal) {
        return;
    }

    function resetToAddMode() {
        const form = modal.querySelector('form');

        if (form) {
            form.reset();

            form.querySelectorAll('input:not([type="hidden"]), textarea').forEach(input => {
                input.value = '';
            });

            form.querySelectorAll('select').forEach(select => {
                select.selectedIndex = 0;
            });
        }

        const hiddenId = modal.querySelector('input[name="id"]');

        if (hiddenId) {
            hiddenId.remove();
        }

        if (title) {
            title.textContent = 'Ajouter un cinéma';
        }

        if (eyebrow) {
            eyebrow.textContent = 'Nouveau cinéma';
        }

        if (subtitle) {
            subtitle.textContent = 'Nouvelle salle du réseau Distopia.';
        }

        if (submitLabel) {
            submitLabel.textContent = 'Ajouter';
        }

        if (icon) {
            icon.className = 'bi bi-plus-lg';
        }

        if (submitIcon) {
            submitIcon.className = 'bi bi-plus-lg';
        }
    }

    modal.addEventListener('show.bs.modal', function (event) {
        const trigger = event.relatedTarget;

        if (trigger?.dataset.mode === 'add') {
            resetToAddMode();
        }
    });

    if (modal.dataset.editMode === 'true') {
        bootstrap.Modal.getOrCreateInstance(modal).show();
    }
});