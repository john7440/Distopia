/*
 * Recherche instantanée dans la liste des films (movies.html)
 *
 * Filtre les affiches déjà affichées sur le titre et le genre, sans recharger la page :
 * sans accent ni majuscule, plusieurs mots se cumulent (« science dune »).
 * Sans JavaScript, le champ reste masqué : la liste complète et le tri restent disponibles.
 */
document.addEventListener('DOMContentLoaded', function () {

    const input = document.getElementById('movieSearch');
    if (!input) return;

    const field = document.querySelector('[data-movie-search-field]');
    const empty = document.getElementById('movieSearchEmpty');
    const status = document.getElementById('movieSearchStatus');

    function normalize(text) {
        return (text || '')
            .normalize('NFD').replace(/\p{Diacritic}/gu, '')
            .toLowerCase()
            .trim();
    }

    const cards = Array.from(document.querySelectorAll('[data-movie-search]')).map(function (card) {
        return { element: card, key: normalize(card.dataset.movieSearch) };
    });

    field.hidden = false;

    input.addEventListener('input', function () {
        const words = normalize(input.value).split(/\s+/).filter(Boolean);
        let count = 0;

        cards.forEach(function (card) {
            const visible = words.every(function (word) { return card.key.includes(word); });
            card.element.hidden = !visible;
            if (visible) count++;
        });

        empty.hidden = count > 0;
        status.textContent = words.length === 0 ? ''
            : (count === 0 ? 'Aucun film trouvé' : (count === 1 ? '1 film trouvé' : count + ' films trouvés'));
    });
});
