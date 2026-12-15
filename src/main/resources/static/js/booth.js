(function () {
  let state = {
    electionId: null,
    pollingStationId: null,
    memberIdentifier: '',
    authorizationToken: null,
    candidates: [],
    selectedCandidateId: null,
    selectedCandidateName: ''
  };

  function showError(msg) {
    const box = document.getElementById('boothAlert');
    box.className = 'bv-alert bv-alert-danger';
    box.textContent = msg;
    box.style.display = 'block';
  }

  function showInfo(msg) {
    const box = document.getElementById('boothAlert');
    box.className = 'bv-alert bv-alert-info';
    box.textContent = msg;
    box.style.display = 'block';
  }

  function clearAlert() {
    const box = document.getElementById('boothAlert');
    box.style.display = 'none';
  }

  function setStep(stepNumber) {
    for (let i = 1; i <= 5; i++) {
      const panel = document.getElementById('boothStep' + i);
      const pill = document.getElementById('stepPill' + i);
      if (panel) panel.style.display = i === stepNumber ? 'block' : 'none';
      if (pill) {
        pill.classList.remove('active', 'done');
        if (i < stepNumber) pill.classList.add('done');
        if (i === stepNumber) pill.classList.add('active');
      }
    }
  }

  function wipeBoothSession() {
    state = {
      electionId: null,
      pollingStationId: null,
      memberIdentifier: '',
      authorizationToken: null,
      candidates: [],
      selectedCandidateId: null,
      selectedCandidateName: ''
    };
    const memberInput = document.getElementById('boothMemberId');
    if (memberInput) memberInput.value = '';
    const errBox = document.getElementById('boothBiometricNote');
    if (errBox) {
      errBox.style.display = 'none';
      errBox.textContent = '';
    }
    const candidateGrid = document.getElementById('ballotCandidateGrid');
    if (candidateGrid) candidateGrid.innerHTML = '';
    const reviewName = document.getElementById('reviewCandidateName');
    if (reviewName) reviewName.textContent = '';
    const receiptOut = document.getElementById('receiptVerifyOutput');
    if (receiptOut) {
      receiptOut.style.display = 'none';
      receiptOut.textContent = '';
    }
    const receiptIn = document.getElementById('receiptVerifyInput');
    if (receiptIn) receiptIn.value = '';
    ['checkVoterName', 'checkVoterId', 'checkDept', 'checkVerification', 'checkBiometric', 'checkStatusMsg', 'checkStationLabel']
      .forEach(function (id) {
        const el = document.getElementById(id);
        if (el) el.textContent = '-';
      });
    setStep(1);
  }

  document.addEventListener('DOMContentLoaded', function () {
    const checkBtn = document.getElementById('btnCheckEligibility');
    const backStep1Btn = document.getElementById('btnBackToStep1');
    const authBtn = document.getElementById('btnAuthorizeBiometric');
    const reviewBtn = document.getElementById('btnReviewBallot');
    const cancelAuthBtn = document.getElementById('btnCancelAuth');
    const backToBallotBtn = document.getElementById('btnBackToBallot');
    const confirmVoteBtn = document.getElementById('btnConfirmVote');
    const resetBtn = document.getElementById('btnResetBooth');
    const verifyReceiptBtn = document.getElementById('btnVerifyReceipt');

    if (!checkBtn) return;

    checkBtn.addEventListener('click', async function () {
      clearAlert();
      const stationSelect = document.getElementById('boothStationId');
      const memberInput = document.getElementById('boothMemberId');
      if (!stationSelect || !stationSelect.value) {
        showError('No active assigned polling station is selected.');
        return;
      }
      if (!memberInput.value.trim()) {
        showError('Please enter the voter Student or Employee ID.');
        return;
      }

      const selectedOpt = stationSelect.options[stationSelect.selectedIndex];
      const pollingStationId = Number(stationSelect.value);
      const electionId = Number(selectedOpt.dataset.electionId);

      checkBtn.disabled = true;
      checkBtn.textContent = 'Checking eligibility...';
      try {
        const res = await window.BioVote.fetchJson('/api/v1/voting/booth-check', {
          method: 'POST',
          body: JSON.stringify({
            electionId: electionId,
            pollingStationId: pollingStationId,
            memberIdentifier: memberInput.value.trim()
          })
        });
        const d = res.data;
        state.electionId = d.electionId;
        state.pollingStationId = d.pollingStationId;
        state.memberIdentifier = d.memberIdentifier;

        document.getElementById('checkStationLabel').textContent =
          'Station ' + d.stationCode + ' — ' + d.stationName + ' (' + d.electionTitle + ')';
        document.getElementById('checkVoterName').textContent = d.voterFullName;
        document.getElementById('checkVoterId').textContent = d.memberIdentifier;
        document.getElementById('checkDept').textContent = d.department;
        document.getElementById('checkVerification').textContent = d.verificationStatus;
        document.getElementById('checkBiometric').textContent = d.biometricStatus;
        document.getElementById('checkEntitlement').textContent = d.entitlementStatus || 'NOT ELIGIBLE';
        document.getElementById('checkStatusMsg').textContent = d.statusMessage;

        const proceedBox = document.getElementById('biometricVerifyControls');
        if (d.canProceedToBiometric) {
          proceedBox.style.display = 'block';
          setStep(2);
        } else {
          proceedBox.style.display = 'none';
          showError(d.statusMessage);
        }
      } catch (err) {
        showError(err.message);
      } finally {
        checkBtn.disabled = false;
        checkBtn.textContent = 'Verify Voter & Eligibility';
      }
    });

    if (backStep1Btn) {
      backStep1Btn.addEventListener('click', function () {
        clearAlert();
        wipeBoothSession();
      });
    }

    authBtn.addEventListener('click', async function () {
      clearAlert();
      const noteEl = document.getElementById('boothBiometricNote');
      if (noteEl) {
        noteEl.style.display = 'none';
        noteEl.textContent = '';
      }

      authBtn.disabled = true;
      authBtn.textContent = 'Requesting challenge...';
      try {
        const optRes = await window.BioVote.fetchJson('/api/v1/voting/biometric/options', {
          method: 'POST',
          body: JSON.stringify({
            electionId: state.electionId,
            pollingStationId: state.pollingStationId,
            memberIdentifier: state.memberIdentifier
          })
        });

        authBtn.textContent = 'Waiting for Touch ID / Passkey...';
        const assertion = await window.BioVote.webauthn.getPasskeyAssertion(optRes.data);

        authBtn.textContent = 'Verifying cryptographic assertion...';
        const res = await window.BioVote.fetchJson('/api/v1/voting/authorize', {
          method: 'POST',
          body: JSON.stringify({
            electionId: state.electionId,
            pollingStationId: state.pollingStationId,
            memberIdentifier: state.memberIdentifier,
            assertion: assertion
          })
        });
        const d = res.data;
        state.authorizationToken = d.authorizationToken;
        state.candidates = d.candidates || [];
        state.selectedCandidateId = null;
        state.selectedCandidateName = '';

        document.getElementById('ballotElectionTitle').textContent = d.electionTitle;
        document.getElementById('ballotStationLabel').textContent = d.stationCode + ' — ' + d.stationName;
        renderCandidateCards(state.candidates);
        showInfo('Passkey verification succeeded. Hand control to the voter to cast their private ballot.');
        setStep(3);
      } catch (err) {
        const formatted = window.BioVote && window.BioVote.webauthn
          ? window.BioVote.webauthn.formatError(err, 'Voter passkey verification')
          : (err.message || 'Passkey verification failed.');
        showError(formatted);
        if (noteEl) {
          noteEl.textContent = formatted + ' You may retry authentication or check the voter\'s registered passkeys.';
          noteEl.style.display = 'block';
        }
      } finally {
        authBtn.disabled = false;
        authBtn.textContent = 'Authenticate with Touch ID / Passkey';
      }
    });

    reviewBtn.addEventListener('click', function () {
      clearAlert();
      if (!state.selectedCandidateId) {
        showError('Please select one candidate before proceeding.');
        return;
      }
      document.getElementById('reviewCandidateName').textContent = state.selectedCandidateName;
      setStep(4);
    });

    if (cancelAuthBtn) {
      cancelAuthBtn.addEventListener('click', async function () {
        clearAlert();
        if (state.authorizationToken && state.pollingStationId) {
          try {
            await window.BioVote.fetchJson('/api/v1/voting/authorizations/revoke', {
              method: 'POST',
              body: JSON.stringify({
                pollingStationId: state.pollingStationId,
                authorizationToken: state.authorizationToken
              })
            });
          } catch (ignored) {
            // Best-effort revocation; reset local session state regardless
          }
        }
        wipeBoothSession();
        showInfo('Active ballot session cleared. Polling station is ready for the next voter.');
      });
    }

    backToBallotBtn.addEventListener('click', function () {
      clearAlert();
      setStep(3);
    });

    confirmVoteBtn.addEventListener('click', async function () {
      clearAlert();
      confirmVoteBtn.disabled = true;
      confirmVoteBtn.textContent = 'Recording anonymous ballot...';
      try {
        const res = await window.BioVote.fetchJson('/api/v1/voting/ballots', {
          method: 'POST',
          body: JSON.stringify({
            electionId: state.electionId,
            pollingStationId: state.pollingStationId,
            authorizationToken: state.authorizationToken,
            candidateId: state.selectedCandidateId
          })
        });
        const receipt = res.data;
        // Clear sensitive ballot selection & token immediately after submission
        state.authorizationToken = null;
        state.selectedCandidateId = null;
        state.selectedCandidateName = '';
        state.candidates = [];
        document.getElementById('ballotCandidateGrid').innerHTML = '';
        document.getElementById('reviewCandidateName').textContent = '';

        document.getElementById('receiptIdDisplay').textContent = receipt.receiptId;
        document.getElementById('receiptElectionTitle').textContent = receipt.electionTitle;
        document.getElementById('receiptTimestamp').textContent = new Date(receipt.submittedAt).toLocaleString();
        document.getElementById('receiptVerifyInput').value = receipt.receiptId;
        setStep(5);
      } catch (err) {
        showError(err.message);
      } finally {
        confirmVoteBtn.disabled = false;
        confirmVoteBtn.textContent = 'Confirm & Cast Secret Ballot';
      }
    });

    resetBtn.addEventListener('click', function () {
      clearAlert();
      wipeBoothSession();
    });

    if (verifyReceiptBtn) {
      verifyReceiptBtn.addEventListener('click', async function () {
        const code = document.getElementById('receiptVerifyInput').value.trim();
        const out = document.getElementById('receiptVerifyOutput');
        if (!code) return;
        try {
          const res = await window.BioVote.fetchJson('/api/v1/voting/receipt/' + encodeURIComponent(code));
          out.className = 'bv-alert bv-alert-success';
          out.textContent = 'Receipt ' + res.data.receiptId + ' is ' + res.data.ballotStatus + ' for "' + res.data.electionTitle + '". Candidate choice is confidential.';
          out.style.display = 'block';
        } catch (err) {
          out.className = 'bv-alert bv-alert-danger';
          out.textContent = err.message;
          out.style.display = 'block';
        }
      });
    }
  });

  function renderCandidateCards(candidates) {
    const container = document.getElementById('ballotCandidateGrid');
    container.innerHTML = '';
    candidates.forEach(function (c) {
      const card = document.createElement('label');
      card.className = 'bv-candidate-option';
      card.innerHTML =
        '<div style="display:flex;align-items:flex-start;gap:0.6rem;">' +
        '  <input type="radio" name="candidateChoice" value="' + c.id + '" style="margin-top:0.25rem;" />' +
        '  <div>' +
        '    <div style="font-weight:700;color:var(--color-primary);font-size:1.05rem;">' + escapeHtml(c.name) + '</div>' +
        '    <div style="font-size:0.83rem;color:var(--bv-muted);margin-bottom:0.45rem;">' + escapeHtml(c.department || '') + (c.memberIdentifier ? ' · ' + escapeHtml(c.memberIdentifier) : '') + '</div>' +
        '    <div style="font-size:0.88rem;color:var(--bv-slate);">' + escapeHtml(c.manifesto || 'No manifesto provided.') + '</div>' +
        '  </div>' +
        '</div>';
      const radio = card.querySelector('input[type="radio"]');
      radio.addEventListener('change', function () {
        document.querySelectorAll('.bv-candidate-option').forEach(el => el.classList.remove('selected'));
        card.classList.add('selected');
        state.selectedCandidateId = c.id;
        state.selectedCandidateName = c.name;
      });
      container.appendChild(card);
    });
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }
})();
