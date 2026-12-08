document.addEventListener('DOMContentLoaded', function () {
    const modal = document.getElementById('modalAddCinema');
    const preview = document.getElementById('imgPreview');
    const imageInput = document.querySelector('input[name="imageUrl"]');
    const title = document.getElementById('cinemaModalTitle');
    const icon = document.getElementById('cinemaModalIcon');
    const submitLabel = document.getElementById('cinemaSubmitLabel');
    const submitIcon = document.getElementById('cinemaSubmitIcon');
    const previewWrapper = document.getElementById('imgPreviewWrapper');
    const eyebrow = document.getElementById('cinemaModalEyebrow');
    const subtitle = document.getElementById('cinemaModalSubtitle');

    // affiche la photo dans l'aperçu, ou l'icône quand il n'y en a pas
    function showPreview(visible) {
        if (preview) {
            preview.classList.toggle('d-none', !visible);
        }
        if (previewWrapper) {
            previewWrapper.classList.toggle('has-image', visible);
        }
    }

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

        if (preview) {
            showPreview(false);
            preview.src = '';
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

    if (preview) {
        preview.addEventListener('error', function () {
            showPreview(false);
        });
    }

    if (imageInput && preview) {
        imageInput.addEventListener('input', function () {
            const value = this.value.trim();

            if (!value) {
                showPreview(false);
                preview.src = '';
                return;
            }

            preview.src = value.startsWith('http') || value.startsWith('/') ? value : '/' + value;
            showPreview(true);
        });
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