# Playbook 5: Networking & Resilient Data

## The Strategy: Network-Bound Resource
Don't just fetch from the network. Build a system that behaves as if the internet is always unreliable.

## Technical Highlights
- **Single Source of Truth**: Data always flows from: `Network -> Database -> UI`. The UI **never** listens to the Network directly (it listens to Room/Database).
- **Sanitized Logging**: A critical requirement for Industrial apps. All PII (Personal Identifiable Information) and Auth tokens are redacted before reaching the logs.
- **LRU HttpClient Cache**: Manages multiple `HttpClient` instances (max 10) for external hosts (S3, CDN, 3P APIs) to prevent memory bloat while maintaining persistent TCP connections.
- **401 Avalanche Mutex**: 🛡️ A guard against concurrent 401 (Unauthorized) failures. Prevents multiple logout triggers or redundant token refresh calls when many parallel requests fail at the same time.

## Why this is Industrial-Grade
1. **Performance & Reliability**: The app feels "instant" because it loads data from the DB first (if available). The LRU Cache ensures high efficiency when interacting with a diverse ecosystem of microservices.
2. **Security**: We proactively prevent PII data from ever being written to disk. The 401 Mutex prevents session hijacking risks and UI flickering during session expiration.
3. **Productivity**: The `MockNetworkEngine` lets you demo the app even in an airplane or a tunnel.

---
*Key implementation: `BaseRepository.networkBoundResource` and `SanitizedLogger`.*
