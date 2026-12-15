# BioVote Biometric Integration Guide

## 1. Simulated Biometric Mode vs. Real Biometrics
The initial BioVote prototype runs exclusively in **Simulated Biometric Mode** (`SimulatedBiometricProvider`):
- **Does NOT** connect to any USB fingerprint reader or OS biometric API (such as macOS Touch ID, which is single-user device authentication rather than a multi-voter polling booth reader).
- **Does NOT** capture, store, or transmit raw fingerprint images or fake ISO/ANSI biometric templates.
- Uses a deterministic, BCrypt-hashed simulation verification passcode (`1234` for seeded demo voters) plus an explicit `simulateFailure` toggle so evaluators can test both successful authentication and biometric mismatch rejection.

## 2. BiometricProvider Abstraction
All enrollment and verification flows depend solely on `com.biovote.biometric.provider.BiometricProvider`:
- `getProviderType()` (`SIMULATED` or `USB_FINGERPRINT`)
- `getProviderName()`
- `isAvailable()`
- `isSimulated()`
- `enroll(BiometricEnrollCommand)`
- `verify(BiometricVerifyCommand)`

## 3. Future USB Fingerprint Scanner Architecture
```
Voting Booth UI / API
        |
  BiometricService
        |
 BiometricProvider (Interface)
   +-----------------------+
   |                       |
SimulatedBiometricProvider  UsbFingerprintProvider
                                   |
                        Local Java Agent (HTTPS/localhost)
                                   |
                         Vendor SDK / Native Driver
                                   |
                          USB Fingerprint Reader
```

## 4. Safety Rules for Hardware Mode
1. **No Silent Fallback:** If `biometric.active_provider` is set to `USB_FINGERPRINT` and the scanner or local agent is disconnected, `UsbFingerprintProvider` throws `503 BIOMETRIC_HARDWARE_UNAVAILABLE`. BioVote never silently falls back to `SIMULATED`.
2. **Explicit Configuration:** Only a `SUPER_ADMIN` (or environment configuration) may switch `BiometricProviderType`.
3. **Platform Compatibility Note:** When selecting hardware in Phase A, verify official macOS (Apple Silicon `aarch64`), Linux, and Windows vendor SDK support before implementation.
