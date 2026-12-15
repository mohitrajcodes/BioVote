(function () {
  window.BioVote = window.BioVote || {};

  window.BioVote.getCsrf = function () {
    const tokenMeta = document.querySelector('meta[name="_csrf"]');
    const headerMeta = document.querySelector('meta[name="_csrf_header"]');
    return {
      token: tokenMeta ? tokenMeta.getAttribute('content') : '',
      header: headerMeta ? headerMeta.getAttribute('content') : 'X-XSRF-TOKEN'
    };
  };

  window.BioVote.fetchJson = async function (url, options) {
    const opts = Object.assign({ method: 'GET', headers: {} }, options || {});
    const csrf = window.BioVote.getCsrf();
    if (opts.method.toUpperCase() !== 'GET' && csrf.token) {
      opts.headers[csrf.header] = csrf.token;
    }
    if (opts.body && !opts.headers['Content-Type']) {
      opts.headers['Content-Type'] = 'application/json';
    }
    const response = await fetch(url, opts);
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
      const msg = data.message || 'Request failed (' + response.status + ')';
      const err = new Error(msg);
      err.status = response.status;
      err.errorCode = data.errorCode || 'REQUEST_ERROR';
      throw err;
    }
    return data;
  };

  document.addEventListener('DOMContentLoaded', function () {
    const navLinks = document.getElementById('bvNavLinks');
    const navToggle = document.getElementById('bvNavToggle');

    if (navLinks) {
      const currentPath = window.location.pathname;
      let bestLink = null;
      let bestLen = -1;
      navLinks.querySelectorAll('a').forEach(function (link) {
        try {
          const linkPath = new URL(link.href, window.location.origin).pathname;
          const matches =
            linkPath === currentPath ||
            (linkPath !== '/' && currentPath.startsWith(linkPath + '/'));
          if (matches && linkPath.length > bestLen) {
            bestLen = linkPath.length;
            bestLink = link;
          }
        } catch (ignored) {}
      });
      if (bestLink) {
        bestLink.classList.add('active');
        bestLink.setAttribute('aria-current', 'page');
      }
    }

    if (navToggle && navLinks) {
      navToggle.addEventListener('click', function () {
        const isOpen = navLinks.classList.toggle('open');
        navToggle.setAttribute('aria-expanded', isOpen ? 'true' : 'false');
      });
    }

    document.querySelectorAll('[data-toggle-password]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        const targetId = btn.getAttribute('data-toggle-password');
        const input = document.getElementById(targetId);
        if (!input) return;
        const isPassword = input.getAttribute('type') === 'password';
        input.setAttribute('type', isPassword ? 'text' : 'password');
        btn.textContent = isPassword ? 'Hide' : 'Show';
      });
    });

    // Accessible confirmation modal replacing browser-native window.confirm()
    const modalBackdrop = document.getElementById('bvConfirmModal');
    const modalTitle = document.getElementById('bvModalTitle');
    const modalMessage = document.getElementById('bvModalMessage');
    const modalConfirmBtn = document.getElementById('bvModalConfirm');
    const modalCancelBtn = document.getElementById('bvModalCancel');
    const modalCloseBtn = document.getElementById('bvModalClose');
    let pendingForm = null;
    let pendingSubmitter = null;
    let lastFocused = null;

    function closeConfirmModal() {
      if (!modalBackdrop) return;
      modalBackdrop.hidden = true;
      modalBackdrop.classList.remove('open');
      pendingForm = null;
      pendingSubmitter = null;
      if (lastFocused && typeof lastFocused.focus === 'function') {
        lastFocused.focus();
      }
      lastFocused = null;
    }

    function openConfirmModal(form, submitter, message) {
      if (!modalBackdrop || !modalConfirmBtn || !modalMessage) {
        return window.confirm(message);
      }
      pendingForm = form;
      pendingSubmitter = submitter || null;
      lastFocused = document.activeElement;

      const isDanger =
        (submitter && submitter.classList.contains('bv-btn-danger')) ||
        /reject|cancel|suspend|reset|revoke/i.test(message);

      if (modalTitle) {
        modalTitle.textContent = isDanger ? 'Confirm Sensitive Action' : 'Confirm Action';
      }
      modalMessage.textContent = message;
      modalConfirmBtn.className = 'bv-btn bv-btn-sm ' + (isDanger ? 'bv-btn-danger' : 'bv-btn-emerald');
      modalConfirmBtn.textContent =
        submitter && submitter.dataset.confirmLabel
          ? submitter.dataset.confirmLabel
          : isDanger
          ? 'Yes, Proceed'
          : 'Confirm & Proceed';

      modalBackdrop.hidden = false;
      modalBackdrop.classList.add('open');
      modalConfirmBtn.focus();
      return false;
    }

    if (modalBackdrop && modalConfirmBtn && modalCancelBtn && modalCloseBtn) {
      modalCancelBtn.addEventListener('click', closeConfirmModal);
      modalCloseBtn.addEventListener('click', closeConfirmModal);
      modalBackdrop.addEventListener('click', function (e) {
        if (e.target === modalBackdrop) closeConfirmModal();
      });
      document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && !modalBackdrop.hidden) {
          closeConfirmModal();
        }
      });
      modalConfirmBtn.addEventListener('click', function () {
        if (!pendingForm) return;
        const formToSubmit = pendingForm;
        const submitterBtn = pendingSubmitter;
        formToSubmit.dataset.confirmedOnce = 'true';
        closeConfirmModal();
        if (typeof formToSubmit.requestSubmit === 'function') {
          formToSubmit.requestSubmit(submitterBtn || undefined);
        } else {
          formToSubmit.submit();
        }
      });
    }

    document.addEventListener('submit', function (e) {
      const form = e.target;
      if (!(form instanceof HTMLFormElement)) return;
      const submitter = e.submitter || null;
      const confirmMsg =
        (submitter && submitter.getAttribute('data-confirm')) ||
        form.getAttribute('data-confirm');

      if (confirmMsg) {
        if (form.dataset.confirmedOnce === 'true') {
          delete form.dataset.confirmedOnce;
        } else {
          e.preventDefault();
          if (openConfirmModal(form, submitter, confirmMsg)) {
            form.dataset.confirmedOnce = 'true';
            if (typeof form.requestSubmit === 'function') {
              form.requestSubmit(submitter || undefined);
            } else {
              form.submit();
            }
          }
          return;
        }
      }

      if (
        form.method &&
        form.method.toUpperCase() === 'POST' &&
        !form.hasAttribute('data-no-loading')
      ) {
        const btn = submitter || form.querySelector('button[type="submit"]');
        Promise.resolve().then(function () {
          if (e.defaultPrevented || !btn || btn.disabled) return;
          btn.setAttribute('aria-busy', 'true');
          btn.disabled = true;
        });
      }
    });
  });

  window.addEventListener('pageshow', function () {
    document.querySelectorAll('button[aria-busy="true"]').forEach(function (btn) {
      btn.removeAttribute('aria-busy');
      btn.disabled = false;
    });
  });
})();
