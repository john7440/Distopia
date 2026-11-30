document.addEventListener('DOMContentLoaded', function () {
    const params = new URLSearchParams(globalThis.location.search);

    // paramètres à usage unique
    const ONE_SHOT_PARAMS = ['loginError', 'openLogin', 'registerError', 'openRegister', 'registered'];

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
        if (path.startsWith('/movie') || path.startsWith('/seances')) return '/movies';
        return path;
    }

    if (params.has('loginError'))    { showModal('loginModal');    showToast('toastLoginError'); }
    if (params.has('openLogin'))     { showModal('loginModal'); }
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

    if (ONE_SHOT_PARAMS.some(name => params.has(name))) {
        ONE_SHOT_PARAMS.forEach(name => params.delete(name));
        const query = params.toString();
        globalThis.history.replaceState(null, '', globalThis.location.pathname
            + (query ? '?' + query : '')
            + globalThis.location.hash);
    }
});