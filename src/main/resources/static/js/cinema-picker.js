/*
 * Choix du cinéma par recherche : département, code postal, ville ou nom
 */
document.addEventListener('DOMContentLoaded', function () {

    const select = document.querySelector('select[data-cinema-picker]');
    if (!select) return;

    const label = document.querySelector('label[for="' + select.id + '"]');

    // ----- données : une entrée par <option> ---
    function normalize(text) {
        return (text || '')
            .normalize('NFD').replace(/\p{Diacritic}/gu, '')
            .toLowerCase()
            .replace(/[^a-z0-9]+/g, ' ')
            .trim();
    }

    const cinemas = Array.from(select.options).map(function (option) {
        const name = option.dataset.name || option.textContent.trim();
        const town = option.dataset.town || '';
        const address = option.dataset.address || '';
        const postcode = (address.match(/\b\d{5}\b/) || [''])[0];
        return {
            id: option.value,
            label: option.textContent.trim(),
            name: name,
            town: town,
            department: option.dataset.department || '',
            postcode: postcode,
            key: normalize(name + ' ' + town)
        };
    });


    function matches(cinema, words) {
        return words.every(function (word) {
            if (/^\d+$/.test(word)) {
                return cinema.department.startsWith(word) || cinema.postcode.startsWith(word)
                    || cinema.key.split(' ').some(function (part) { return part.startsWith(word); });
            }
            return cinema.key.includes(word);
        });
    }

    function search(query) {
        const words = normalize(query).split(' ').filter(Boolean);
        return words.length === 0 ? cinemas : cinemas.filter(function (cinema) {
            return matches(cinema, words);
        });
    }

    // ----- interface -----
    const current = cinemas.find(function (cinema) { return cinema.id === select.value; }) || cinemas[0];
    const inputId = select.id + 'Search';
    const listId = select.id + 'List';

    const box = document.createElement('div');
    box.className = 'cinema-combobox';
    box.innerHTML =
        '<i class="bi bi-search cinema-combobox-icon" aria-hidden="true"></i>' +
        '<input type="text" id="' + inputId + '" class="form-control" role="combobox"' +
        ' aria-autocomplete="list" aria-expanded="false" aria-controls="' + listId + '" aria-describedby="' + inputId + 'Hint"' +
        ' autocomplete="off" autocapitalize="off" spellcheck="false">' +
        '<div class="cinema-popup" hidden>' +
        '<ul id="' + listId + '" class="cinema-listbox" role="listbox"></ul>' +
        '<p class="cinema-empty" hidden></p>' +
        '</div>';

    const HINT = 'Département (ex. 40), code postal, ville ou nom';

    const hint = document.createElement('span');
    hint.id = inputId + 'Hint';
    hint.className = 'visually-hidden';
    hint.textContent = HINT;

    const status = document.createElement('div');
    status.className = 'visually-hidden';
    status.setAttribute('role', 'status');

    select.hidden = true;
    select.after(box, hint, status);
    if (label) label.htmlFor = inputId;

    if (label) {
        const row = document.createElement('div');
        row.className = 'cinema-label-row';
        const info = document.createElement('button');
        info.type = 'button';
        info.className = 'cinema-info';
        info.title = HINT;                       // sert d'infobulle native si Bootstrap n'est pas chargé
        info.setAttribute('aria-label', 'Aide pour la recherche de cinéma');
        info.innerHTML = '<i class="bi bi-info-circle" aria-hidden="true"></i>';
        label.before(row);
        row.append(label, info);

        if (window.bootstrap && window.bootstrap.Tooltip) {
            const tooltip = new window.bootstrap.Tooltip(info, { placement: 'right', trigger: 'hover focus' });
            info.addEventListener('keydown', function (event) {
                if (event.key === 'Escape') tooltip.hide();
            });
        }
    }

    const input = box.querySelector('input');
    const popup = box.querySelector('.cinema-popup');
    const list = box.querySelector('.cinema-listbox');
    const empty = box.querySelector('.cinema-empty');

    let results = cinemas;
    let activeIndex = -1;
    let typed = false;

    input.value = current.label;

    function optionId(cinema) {
        return listId + '-' + cinema.id;
    }

    function render() {
        list.textContent = '';
        results.forEach(function (cinema, index) {
            const item = document.createElement('li');
            item.id = optionId(cinema);
            item.setAttribute('role', 'option');
            item.setAttribute('aria-selected', 'false');
            item.className = 'cinema-option';
            item.dataset.index = String(index);

            const text = document.createElement('span');
            text.className = 'cinema-option-text';
            const name = document.createElement('span');
            name.className = 'cinema-option-name';
            name.textContent = cinema.name;
            const meta = document.createElement('span');
            meta.className = 'cinema-option-meta';
            meta.textContent = [cinema.town, cinema.department ? '(' + cinema.department + ')' : '']
                .filter(Boolean).join(' ');
            text.append(name, meta);
            item.append(text);

            if (cinema.id === current.id) {
                item.classList.add('is-current');
                const check = document.createElement('i');
                check.className = 'bi bi-check2';
                check.setAttribute('aria-hidden', 'true');
                const sr = document.createElement('span');
                sr.className = 'visually-hidden';
                sr.textContent = ' (cinéma affiché)';
                name.append(sr);
                item.append(check);
            }
            list.append(item);
        });

        const none = results.length === 0;
        list.hidden = none;
        empty.hidden = !none;
        empty.textContent = none ? 'Aucun cinéma ne correspond à « ' + input.value.trim() + ' ».' : '';

        input.setAttribute('aria-expanded', String(!popup.hidden && !none));
        updateActive();
    }

    // met en évidence l'option active sans reconstruire la liste (le défilement est conservé)
    function updateActive() {
        Array.from(list.children).forEach(function (item, index) {
            const active = index === activeIndex;
            item.classList.toggle('is-active', active);
            item.setAttribute('aria-selected', active ? 'true' : 'false');
        });
        if (activeIndex >= 0 && results[activeIndex]) {
            input.setAttribute('aria-activedescendant', optionId(results[activeIndex]));
            const active = list.children[activeIndex];
            if (active) active.scrollIntoView({ block: 'nearest' });
        } else {
            input.removeAttribute('aria-activedescendant');
        }
    }

    function announce() {
        const n = results.length;
        status.textContent = n === 0 ? 'Aucun cinéma trouvé'
            : (n === 1 ? '1 cinéma trouvé' : n + ' cinémas trouvés');
    }

    function open() {
        popup.hidden = false;
        render();
    }

    function close() {
        popup.hidden = true;
        activeIndex = -1;
        input.setAttribute('aria-expanded', 'false');
        input.removeAttribute('aria-activedescendant');
    }

    function cancel() {
        close();
        typed = false;
        input.value = current.label;
    }

    function setActive(index) {
        activeIndex = index;
        updateActive();
    }

    function choose(cinema) {
        if (cinema.id === current.id) {
            cancel();
            return;
        }
        select.value = cinema.id;
        input.value = cinema.label;
        close();
        select.dispatchEvent(new Event('change', { bubbles: true }));
    }

    function openList() {
        results = typed ? search(input.value) : cinemas;
        activeIndex = typed ? (results.length > 0 ? 0 : -1) : results.indexOf(current);
        open();
        announce();
    }

    // ----- évènements -----
    input.addEventListener('focus', function () {
        input.select();
        if (popup.hidden) openList();
    });

    input.addEventListener('click', function () {
        if (popup.hidden) openList();
    });

    input.addEventListener('input', function () {
        typed = true;
        results = search(input.value);
        activeIndex = results.length > 0 ? 0 : -1;
        open();
        announce();
    });

    input.addEventListener('keydown', function (event) {
        switch (event.key) {
            case 'ArrowDown':
            case 'ArrowUp': {
                event.preventDefault();
                if (popup.hidden) {
                    openList();
                    return;
                }
                if (results.length === 0) return;
                const step = event.key === 'ArrowDown' ? 1 : -1;
                const start = activeIndex < 0
                    ? (step === 1 ? 0 : results.length - 1)
                    : (activeIndex + step + results.length) % results.length;
                setActive(start);
                break;
            }
            case 'Enter':
                event.preventDefault();
                if (!popup.hidden && activeIndex >= 0) {
                    choose(results[activeIndex]);
                } else if (!popup.hidden && results.length === 1) {
                    choose(results[0]);
                }
                break;
            case 'Escape':
                if (!popup.hidden) {
                    event.preventDefault();
                    cancel();
                    input.select();
                }
                break;
            case 'Tab':
                cancel();
                break;
            default:
                break;
        }
    });

    input.addEventListener('blur', cancel);

    input.addEventListener('change', function (event) {
        event.stopPropagation();
    });

    popup.addEventListener('mousedown', function (event) {
        event.preventDefault();
    });

    popup.addEventListener('mousemove', function (event) {
        const item = event.target.closest('.cinema-option');
        if (item && Number(item.dataset.index) !== activeIndex) {
            setActive(Number(item.dataset.index));
        }
    });

    popup.addEventListener('click', function (event) {
        const item = event.target.closest('.cinema-option');
        if (item) choose(results[Number(item.dataset.index)]);
    });
});
