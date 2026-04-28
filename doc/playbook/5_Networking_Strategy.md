# Playbook 5: Networking & Resilient Data

## The Strategy: Network-Bound Resource
Don't just fetch from the network. Build a system that behaves as if the internet is always unreliable.

## Technical Highlights
- **Single Source of Truth**: Data always flows from: `Network -> Database -> UI`. The UI **never** listens to the Network directly (it listens to Room/Database).
- **Sanitized Logging**: A critical requirement for Alpha apps. All PII (Personal Identifiable Information) and Auth tokens are redacted before reaching the logs.
- **Mock-Driven Development**: We decouple the UI from the Backend state using a `MockNetworkEngine` (configured via flavors), allowing UI/UX teams to work while the backend is still being built.

## Why this is Alpha-Grade
1. **User Experience**: The app feels "instant" because it loads data from the DB first (if available), then updates seamlessly when the network responds.
2. **Security**: We proactively prevent PII data from ever being written to disk or sent to logging services like Crashlytics.
3. **Productivity**: The `MockNetworkEngine` lets you demo the app even in an airplane or a tunnel.

---
*Key implementation: `BaseRepository.networkBoundResource` and `SanitizedLogger`.*
