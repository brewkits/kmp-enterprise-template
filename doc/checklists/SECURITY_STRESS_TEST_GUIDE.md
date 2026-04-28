# 🛡️ Security Stress Test Guide (Beta Preparation)

## 1. PII Leakage Test (Logcat Audit)
**Objective**: Ensure no Personally Identifiable Information (PII) or secrets are leaked to system logs.

- **Action**: Run the app and perform all UI flows.
- **Verification**: 
  ```bash
  adb logcat -d | grep -E "password|token|bearer|email|cvv"
  ```
- **Target**: ZERO matches. Any match indicates a failure in `SanitizedLogger` or `PiiRedactingTree`.

## 2. Crypto Engine Stress Test
**Objective**: Verify the reliability of native memory pinning and encryption under load.

- **Test Scenario**: Encrypt and decrypt 1000 small blocks of data (32 bytes) in rapid succession on multiple threads.
- **Failure Condition**: Any crash or `AccessViolation` (signaling memory pointer corruption).
- **Target**: 100% success rate with stable PSS memory consumption.

## 3. Auth Integrity & Token Hijacking
**Objective**: Ensure tokens are stored safely and refresh logic is secure.

- **Test A (Secure Storage)**: Attempt to read tokens via `adb shell` on a non-rooted device. (Should be impossible/encrypted).
- **Test B (401 Loop)**: Simulate a failing Refresh Token API. 
- **Target**: App must logout the user after 3 failed refresh attempts, avoiding a network loop.

## 4. SSL Pinning Bypass Simulation
**Objective**: Verify that the app rejects untrusted proxies.

- **Action**: Run the app through a proxy (e.g., Charles Proxy or Proxyman) with a self-signed certificate.
- **Target**: All API calls must fail with an `SSLHandshakeException`. 

---
**Status**: 🛠 Ready for execution in Phase Beta.
