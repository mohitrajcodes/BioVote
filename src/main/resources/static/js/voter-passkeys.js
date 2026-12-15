(function () {
  function showAlert(type, message) {
    const box = document.getElementById('passkeyAlert');
    if (!box) return;
    box.className = 'bv-alert ' + (type === 'error' ? 'bv-alert-danger' : 'bv-alert-success');
    box.textContent = message;
    box.style.display = 'block';
  }

  function clearAlert() {
    const box = document.getElementById('passkeyAlert');
    if (box) {
      box.style.display = 'none';
      box.textContent = '';
    }
  }

  function formatDate(iso) {
    if (!iso) return 'Never';
    try {
      return new Date(iso).toLocaleString();
    } catch (e) {
      return iso;
    }
  }

  async function refreshPasskeyCapabilityBanner() {
    const el = document.getElementById('passkeyCapabilityStatus');
    if (!el || !window.BioVote || !window.BioVote.webauthn) return;
    const cap = await window.BioVote.webauthn.detectCapabilities();
    if (!cap.supported) {
      el.className = 'bv-alert bv-alert-danger';
      el.textContent = 'WebAuthn is not supported in this browser. Open BioVote in macOS Safari, Chrome, or Edge.';
    } else if (!cap.secureContext) {
      el.className = 'bv-alert bv-alert-danger';
      el.textContent = 'Insecure context detected. Access BioVote over http://localhost:8080 or HTTPS to use Touch ID / Passkeys.';
    } else if (cap.platformAuthenticator) {
      el.className = 'bv-alert bv-alert-info';
      el.textContent = 'Built-in platform biometric authenticator (Touch ID / Face ID / Windows Hello) is available on this device.';
    } else {
      el.className = 'bv-alert bv-alert-warning';
      el.textContent = 'No built-in platform biometric authenticator detected on this browser; you can still enroll a cross-device passkey (phone QR) or hardware key.';
    }
  }

  function renderPasskeysTable(credentials) {
    const tbody = document.getElementById('passkeysTableBody');
    const emptyState = document.getElementById('passkeysEmptyState');
    const tableWrap = document.getElementById('passkeysTableWrap');
    if (!tbody || !emptyState || !tableWrap) return;

    tbody.innerHTML = '';
    if (!Array.isArray(credentials) || credentials.length === 0) {
      emptyState.style.display = 'block';
      tableWrap.style.display = 'none';
      return;
    }

    emptyState.style.display = 'none';
    tableWrap.style.display = 'block';

    credentials.forEach(function (cred) {
      const tr = document.createElement('tr');
      const isActive = cred.status === 'ACTIVE';
      const statusBadge = isActive
        ? '<span class="bv-badge bv-badge-success">ACTIVE</span>'
        : '<span class="bv-badge bv-badge-danger">REVOKED</span>';

      const syncNote = cred.backupEligible
        ? (cred.backupState ? 'Synced Passkey' : 'Device-Bound / Sync Capable')
        : 'Device-Bound';

      tr.innerHTML =
        '<td><strong>' + escapeHtml(cred.label || 'Passkey') + '</strong><div style="font-size:0.78rem;color:var(--bv-muted);">' + escapeHtml(syncNote) + '</div></td>' +
        '<td><code>' + escapeHtml(cred.credentialIdPreview) + '</code><div style="font-size:0.76rem;color:var(--bv-muted);">' + escapeHtml(cred.transports || 'platform/hybrid') + '</div></td>' +
        '<td>' + statusBadge + (cred.revocationReason ? '<div style="font-size:0.75rem;color:var(--bv-muted);">' + escapeHtml(cred.revocationReason) + '</div>' : '') + '</td>' +
        '<td style="font-size:0.82rem;">' + escapeHtml(formatDate(cred.createdAt)) + '</td>' +
        '<td style="font-size:0.82rem;">' + escapeHtml(formatDate(cred.lastUsedAt)) + '</td>' +
        '<td>' + (isActive
          ? '<button type="button" class="bv-btn bv-btn-danger bv-btn-sm" data-revoke-id="' + cred.id + '" data-revoke-label="' + escapeHtml(cred.label || 'Passkey') + '">Revoke</button>'
          : '<span style="font-size:0.8rem;color:var(--bv-muted);">Revoked</span>') + '</td>';

      tbody.appendChild(tr);
    });

    tbody.querySelectorAll('[data-revoke-id]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        openRevokePanel(Number(btn.getAttribute('data-revoke-id')), btn.getAttribute('data-revoke-label'));
      });
    });
  }

  async function reloadCredentials() {
    const res = await window.BioVote.fetchJson('/api/v1/webauthn/credentials');
    renderPasskeysTable(res.data || []);
    const activeCount = (res.data || []).filter(c => c.status === 'ACTIVE').length;
    const enrollmentBadge = document.getElementById('voterBiometricStatusBadge');
    if (enrollmentBadge) {
      enrollmentBadge.textContent = activeCount > 0 ? 'ENROLLED' : 'NOT_ENROLLED';
      enrollmentBadge.className = 'bv-badge ' + (activeCount > 0 ? 'bv-badge-success' : 'bv-badge-warning');
    }
    const countLabel = document.getElementById('activePasskeyCount');
    if (countLabel) {
      countLabel.textContent = String(activeCount);
    }
  }

  function openRevokePanel(credentialRowId, label) {
    clearAlert();
    const panel = document.getElementById('passkeyRevokePanel');
    const idInput = document.getElementById('revokeCredentialRowId');
    const labelSpan = document.getElementById('revokeTargetLabel');
    const passwordInput = document.getElementById('revokeCurrentPassword');
    const reasonInput = document.getElementById('revokeReason');
    if (!panel || !idInput || !labelSpan) return;
    idInput.value = String(credentialRowId);
    labelSpan.textContent = label;
    if (passwordInput) passwordInput.value = '';
    if (reasonInput) reasonInput.value = '';
    panel.style.display = 'block';
    panel.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }

  function closeRevokePanel() {
    const panel = document.getElementById('passkeyRevokePanel');
    if (panel) panel.style.display = 'none';
  }

  function escapeHtml(str) {
    return String(str || '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  document.addEventListener('DOMContentLoaded', function () {
    refreshPasskeyCapabilityBanner();

    const registerBtn = document.getElementById('btnRegisterPasskey');
    if (registerBtn) {
      registerBtn.addEventListener('click', async function () {
        clearAlert();
        const labelInput = document.getElementById('passkeyLabel');
        const attachmentSelect = document.getElementById('passkeyAttachment');
        const label = labelInput && labelInput.value.trim() ? labelInput.value.trim() : null;
        const authenticatorAttachment = attachmentSelect && attachmentSelect.value ? attachmentSelect.value : null;

        registerBtn.disabled = true;
        registerBtn.textContent = 'Waiting for Touch ID / Passkey...';
        try {
          const optRes = await window.BioVote.fetchJson('/api/v1/webauthn/register/options', {
            method: 'POST',
            body: JSON.stringify({
              label: label,
              authenticatorAttachment: authenticatorAttachment
            })
          });
          const attestationPayload = await window.BioVote.webauthn.createPasskey(optRes.data);
          attestationPayload.label = label;

          const finishRes = await window.BioVote.fetchJson('/api/v1/webauthn/register/finish', {
            method: 'POST',
            body: JSON.stringify(attestationPayload)
          });

          if (labelInput) labelInput.value = '';
          showAlert('success', finishRes.message || 'Passkey registered successfully.');
          await reloadCredentials();
        } catch (err) {
          showAlert('error', window.BioVote.webauthn.formatError(err, 'Passkey registration'));
        } finally {
          registerBtn.disabled = false;
          registerBtn.textContent = 'Register Passkey (Touch ID / Device Biometric)';
        }
      });
    }

    const cancelRevokeBtn = document.getElementById('btnCancelRevoke');
    if (cancelRevokeBtn) {
      cancelRevokeBtn.addEventListener('click', closeRevokePanel);
    }

    const revokeWithPasswordBtn = document.getElementById('btnRevokeWithPassword');
    if (revokeWithPasswordBtn) {
      revokeWithPasswordBtn.addEventListener('click', async function () {
        clearAlert();
        const idVal = document.getElementById('revokeCredentialRowId').value;
        const pwd = document.getElementById('revokeCurrentPassword').value;
        const reason = document.getElementById('revokeReason').value.trim();
        if (!pwd) {
          showAlert('error', 'Enter your current account password or reauthenticate with Touch ID / Passkey to revoke.');
          return;
        }
        revokeWithPasswordBtn.disabled = true;
        try {
          const res = await window.BioVote.fetchJson('/api/v1/webauthn/credentials/' + idVal + '/revoke', {
            method: 'POST',
            body: JSON.stringify({
              currentPassword: pwd,
              reason: reason || null
            })
          });
          closeRevokePanel();
          showAlert('success', res.message || 'Passkey revoked.');
          await reloadCredentials();
        } catch (err) {
          showAlert('error', err.message || 'Failed to revoke passkey.');
        } finally {
          revokeWithPasswordBtn.disabled = false;
        }
      });
    }

    const revokeWithPasskeyBtn = document.getElementById('btnRevokeWithPasskey');
    if (revokeWithPasskeyBtn) {
      revokeWithPasskeyBtn.addEventListener('click', async function () {
        clearAlert();
        const idVal = document.getElementById('revokeCredentialRowId').value;
        const reason = document.getElementById('revokeReason').value.trim();
        revokeWithPasskeyBtn.disabled = true;
        revokeWithPasskeyBtn.textContent = 'Waiting for Touch ID / Passkey...';
        try {
          const optRes = await window.BioVote.fetchJson('/api/v1/webauthn/credentials/manage-options', {
            method: 'POST',
            body: JSON.stringify({})
          });
          const assertion = await window.BioVote.webauthn.getPasskeyAssertion(optRes.data);
          const res = await window.BioVote.fetchJson('/api/v1/webauthn/credentials/' + idVal + '/revoke', {
            method: 'POST',
            body: JSON.stringify({
              assertion: assertion,
              reason: reason || null
            })
          });
          closeRevokePanel();
          showAlert('success', res.message || 'Passkey revoked.');
          await reloadCredentials();
        } catch (err) {
          showAlert('error', window.BioVote.webauthn.formatError(err, 'Passkey reauthentication'));
        } finally {
          revokeWithPasskeyBtn.disabled = false;
          revokeWithPasskeyBtn.textContent = 'Confirm with Touch ID / Passkey';
        }
      });
    }

    document.querySelectorAll('[data-revoke-id]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        openRevokePanel(Number(btn.getAttribute('data-revoke-id')), btn.getAttribute('data-revoke-label'));
      });
    });
  });
})();
