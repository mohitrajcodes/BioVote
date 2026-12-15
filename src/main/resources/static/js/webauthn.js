(function () {
  window.BioVote = window.BioVote || {};

  function bufferToBase64Url(buffer) {
    const bytes = buffer instanceof Uint8Array ? buffer : new Uint8Array(buffer);
    let binary = '';
    for (let i = 0; i < bytes.byteLength; i++) {
      binary += String.fromCharCode(bytes[i]);
    }
    return btoa(binary)
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/g, '');
  }

  function base64UrlToBuffer(base64url) {
    if (!base64url) {
      return new Uint8Array(0).buffer;
    }
    const base64 = base64url.replace(/-/g, '+').replace(/_/g, '/');
    const padLength = (4 - (base64.length % 4)) % 4;
    const padded = base64 + '='.repeat(padLength);
    const binary = atob(padded);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    return bytes.buffer;
  }

  function isSupported() {
    return Boolean(
      window.PublicKeyCredential &&
      navigator.credentials &&
      typeof navigator.credentials.create === 'function' &&
      typeof navigator.credentials.get === 'function'
    );
  }

  async function detectCapabilities() {
    const supported = isSupported();
    const secureContext = Boolean(window.isSecureContext);
    let platformAuthenticator = false;
    if (supported && typeof PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable === 'function') {
      try {
        platformAuthenticator = await PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable();
      } catch (ignored) {
        platformAuthenticator = false;
      }
    }
    return {
      supported: supported,
      secureContext: secureContext,
      platformAuthenticator: platformAuthenticator
    };
  }

  function buildCreationPublicKey(options) {
    const publicKey = {
      challenge: base64UrlToBuffer(options.challenge),
      rp: {
        id: options.rp.id,
        name: options.rp.name
      },
      user: {
        id: base64UrlToBuffer(options.user.id),
        name: options.user.name,
        displayName: options.user.displayName
      },
      pubKeyCredParams: options.pubKeyCredParams,
      timeout: options.timeout || 120000,
      attestation: options.attestation || 'none',
      authenticatorSelection: Object.assign({}, options.authenticatorSelection || {})
    };
    if (!publicKey.authenticatorSelection.authenticatorAttachment) {
      delete publicKey.authenticatorSelection.authenticatorAttachment;
    }
    if (Array.isArray(options.excludeCredentials) && options.excludeCredentials.length > 0) {
      publicKey.excludeCredentials = options.excludeCredentials.map(function (cred) {
        const mapped = {
          type: cred.type || 'public-key',
          id: base64UrlToBuffer(cred.id)
        };
        if (Array.isArray(cred.transports) && cred.transports.length > 0) {
          mapped.transports = cred.transports;
        }
        return mapped;
      });
    }
    return publicKey;
  }

  async function createPasskey(options) {
    if (!isSupported()) {
      throw new Error('This browser does not support WebAuthn / Passkey registration. Use Safari, Chrome, Edge, or Firefox over localhost or HTTPS.');
    }
    if (!window.isSecureContext) {
      throw new Error('WebAuthn requires a secure context (HTTPS or http://localhost).');
    }
    const publicKey = buildCreationPublicKey(options);
    const credential = await navigator.credentials.create({ publicKey: publicKey });
    if (!credential || !credential.response) {
      throw new Error('No passkey credential was returned by the authenticator.');
    }
    const transports = typeof credential.response.getTransports === 'function'
      ? credential.response.getTransports()
      : [];

    return {
      challenge: options.challenge,
      id: credential.id,
      rawId: bufferToBase64Url(credential.rawId),
      type: credential.type || 'public-key',
      response: {
        clientDataJSON: bufferToBase64Url(credential.response.clientDataJSON),
        attestationObject: bufferToBase64Url(credential.response.attestationObject),
        transports: transports
      }
    };
  }

  function buildRequestPublicKey(options) {
    const publicKey = {
      challenge: base64UrlToBuffer(options.challenge),
      rpId: options.rpId,
      timeout: options.timeout || 120000,
      userVerification: options.userVerification || 'required'
    };
    if (Array.isArray(options.allowCredentials) && options.allowCredentials.length > 0) {
      publicKey.allowCredentials = options.allowCredentials.map(function (cred) {
        const mapped = {
          type: cred.type || 'public-key',
          id: base64UrlToBuffer(cred.id)
        };
        if (Array.isArray(cred.transports) && cred.transports.length > 0) {
          mapped.transports = cred.transports;
        }
        return mapped;
      });
    }
    return publicKey;
  }

  async function getPasskeyAssertion(options) {
    if (!isSupported()) {
      throw new Error('This browser does not support WebAuthn / Passkey verification.');
    }
    if (!window.isSecureContext) {
      throw new Error('WebAuthn requires a secure context (HTTPS or http://localhost).');
    }
    const publicKey = buildRequestPublicKey(options);
    const assertion = await navigator.credentials.get({ publicKey: publicKey });
    if (!assertion || !assertion.response) {
      throw new Error('No passkey assertion was returned by the authenticator.');
    }
    return {
      challenge: options.challenge,
      credentialId: assertion.id,
      rawId: bufferToBase64Url(assertion.rawId),
      clientDataJSON: bufferToBase64Url(assertion.response.clientDataJSON),
      authenticatorData: bufferToBase64Url(assertion.response.authenticatorData),
      signature: bufferToBase64Url(assertion.response.signature),
      userHandle: assertion.response.userHandle
        ? bufferToBase64Url(assertion.response.userHandle)
        : null
    };
  }

  function formatWebAuthnError(err, actionLabel) {
    if (!err) return 'WebAuthn operation failed.';
    if (err.name === 'NotAllowedError') {
      return (actionLabel || 'Authentication') +
        ' was cancelled, timed out, or no matching Touch ID / cross-device passkey was presented.';
    }
    if (err.name === 'InvalidStateError') {
      return 'A passkey on this authenticator is already registered for your account.';
    }
    if (err.name === 'SecurityError') {
      return 'Browser blocked WebAuthn due to origin / RP ID mismatch. Access BioVote on http://localhost:8080 (or configured HTTPS origin).';
    }
    if (err.name === 'NotSupportedError') {
      return 'This browser or authenticator does not support the required FIDO2 passkey parameters.';
    }
    return err.message || 'WebAuthn error occurred.';
  }

  window.BioVote.webauthn = {
    isSupported: isSupported,
    detectCapabilities: detectCapabilities,
    createPasskey: createPasskey,
    getPasskeyAssertion: getPasskeyAssertion,
    formatError: formatWebAuthnError
  };
})();
