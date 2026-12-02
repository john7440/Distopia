/**
 * Visionneuse de la galerie d'un film :
 * ouvre la grande image de la miniature cliquée, puis permet de naviguer
 * avec les boutons ou les flèches du clavier
 */
document.addEventListener('DOMContentLoaded', function () {
    const modal = document.getElementById('galleryModal');
    if (!modal) return;

    const items = Array.from(document.querySelectorAll('.gallery-item'));
    const image = document.getElementById('galleryModalImg');
    const counter = document.getElementById('galleryModalCounter');
    const previous = modal.querySelector('[data-gallery-prev]');
    const next = modal.querySelector('[data-gallery-next]');
    let current = 0;

    function show(index) {
        current = (index + items.length) % items.length;
        image.src = items[current].dataset.full;
        image.alt = 'Image ' + (current + 1) + ' sur ' + items.length;
        counter.textContent = (current + 1) + ' / ' + items.length;
    }

    modal.addEventListener('show.bs.modal', function (event) {
        show(Number(event.relatedTarget.dataset.galleryIndex));
    });

    modal.addEventListener('hidden.bs.modal', function () {
        image.removeAttribute('src');
    });

    if (previous) previous.addEventListener('click', function () { show(current - 1); });
    if (next) next.addEventListener('click', function () { show(current + 1); });

    modal.addEventListener('keydown', function (event) {
        if (event.key === 'ArrowLeft') show(current - 1);
        if (event.key === 'ArrowRight') show(current + 1);
    });
});
