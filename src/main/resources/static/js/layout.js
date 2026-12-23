document.addEventListener('DOMContentLoaded', function () {
    const params = new URLSearchParams(globalThis.location.search);

    // paramètres à usage unique
    const ONE_SHOT_PARAMS = ['loginError', 'loginBlocked', 'openLogin', 'registerError', 'openRegister', 'registered'];

    function showToast(id, delay = 4000) {
        const el = document.getElementById(id);
        if (!el) return;
        new bootstrap.Toast(el, { delay }).show();
    }

    function showModal(id) {
        const el = document.getElementById(id);
        if (!el) return;
        bootstrap.Modal.getOrCreateInstance(el).show();
    }

    //section de la navbar qui correspond à l'URL courante
    function navSection(path) {
        if (path === '/') return '/index';
        if (path.startsWith('/movie')) return '/movies';
        return path;
    }

    // boutons « Retour » : on revient à la page précédente quand il y en a une, sinon le lien sert de repli
    document.querySelectorAll('[data-history-back]').forEach(function (link) {
        link.addEventListener('click', function (event) {
            if (globalThis.history.length > 1) {
                event.preventDefault();
                globalThis.history.back();
            }
        });
    });

    //bouton oeil
    document.querySelectorAll('[data-password-toggle]').forEach(function (button) {
        const input = document.getElementById(button.dataset.passwordToggle);
        const icon = button.querySelector('i');

        function setVisible(visible) {
            input.type = visible ? 'text' : 'password';
            button.setAttribute('aria-pressed', String(visible));
            icon.className = visible ? 'bi bi-eye-slash' : 'bi bi-eye';
        }

        button.addEventListener('click', function () { setVisible(input.type === 'password'); });
        input.form.addEventListener('submit', function () { setVisible(false); });
        button.closest('.modal').addEventListener('hidden.bs.modal', function () { setVisible(false); });
    });

    if (params.has('loginError'))    { showModal('loginModal');    showToast('toastLoginError'); }
    if (params.has('openLogin'))     { showModal('loginModal'); }
    if (params.has('loginBlocked'))  { showModal('loginModal'); }
    if (params.has('registerError')) { showModal('registerModal'); showToast('toastRegisterError'); }
    if (params.has('openRegister'))  { showModal('registerModal'); }
    if (params.has('registered'))    { showModal('loginModal');    showToast('toastRegistered'); }

    // lien nav actif
    const currentSection = navSection(globalThis.location.pathname);
    document.querySelectorAll('#mainNavbar .nav-link').forEach(function (link) {
        if (new URL(link.href).pathname === currentSection) {
            link.classList.add('active');
            link.setAttribute('aria-current', 'page');
        }
    });

    // Alertes à fermeture automatique
    // le minuteur est suspendu tant que la souris ou le clavier est sur l'alerte
    document.querySelectorAll('.alert[data-auto-dismiss]').forEach(function (alertEl) {
        const delay = Number.parseInt(alertEl.dataset.autoDismiss, 10) || 8000;
        let timer = null;

        function start() {
            clearTimeout(timer);
            timer = setTimeout(function () {
                bootstrap.Alert.getOrCreateInstance(alertEl).close();
            }, delay);
        }

        function stop() {
            clearTimeout(timer);
        }

        alertEl.addEventListener('mouseenter', stop);
        alertEl.addEventListener('mouseleave', start);
        alertEl.addEventListener('focusin', stop);
        alertEl.addEventListener('focusout', start);
        start();
    });

    if (ONE_SHOT_PARAMS.some(name => params.has(name))) {
        ONE_SHOT_PARAMS.forEach(name => params.delete(name));
        const query = params.toString();
        globalThis.history.replaceState(null, '', globalThis.location.pathname
            + (query ? '?' + query : '')
            + globalThis.location.hash);
    }
});