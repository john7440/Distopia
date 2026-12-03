/*
 * Bande-annonce à la demande
 *
 * Au chargement, la page ne contacte pas YouTube : elle affiche une image et le bouton "Lire la bande-annonce"
 * Le clic sur ce bouton, après la mention d'information, crée le lecteur youtube-nocookie.com et lance la vidéo.
 */
document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('.trailer-play[data-trailer-src]').forEach(function (button) {
        let url;
        try {
            url = new URL(button.dataset.trailerSrc);
        } catch (e) {
            return;
        }
        if (url.protocol !== 'https:') return;

        button.hidden = false;
        button.addEventListener('click', function () {
            url.searchParams.set('autoplay', '1');

            const iframe = document.createElement('iframe');
            iframe.src = url.href;
            iframe.title = button.dataset.trailerTitle;
            iframe.allow = 'accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture';
            iframe.allowFullscreen = true;
            iframe.referrerPolicy = 'strict-origin-when-cross-origin';


            const stage = button.closest('.trailer-stage');
            button.closest('.trailer-facade').replaceWith(iframe);
            const notice = stage.querySelector('.trailer-notice');
            if (notice) notice.remove();
            iframe.focus();
        });
    });
});
