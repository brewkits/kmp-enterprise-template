# KMP Industrial Base Documentation

Comprehensive documentation for the `kmp_base` industrial-grade framework.

## 🏛️ Architecture & Strategy
Documents for architecture evaluation and decision making.

- **[ARCHITECTURE.md](./architecture/ARCHITECTURE.md)** - Module structure research and dependency rules.
- **[KMP-RESEARCH-ARCHITECTURE.md](./architecture/KMP-RESEARCH-ARCHITECTURE.md)** - Research into future KMP patterns.
- **[KMP-RESEARCH-VISUAL-GUIDE.md](./architecture/KMP-RESEARCH-VISUAL-GUIDE.md)** - Visual diagrams of research patterns.
- **[TECHNICAL_BLUEPRINT.md](./blueprints/TECHNICAL_BLUEPRINT.md)** - Research into custom MVI and sequential processing.
- **[UI_INTEGRATION_STRATEGY.md](./guides/UI_INTEGRATION_STRATEGY.md)** - Evaluating Compose Multiplatform vs. Native UI.
- **[MICRO_FRONTENDS_KMP.md](./guides/MICRO_FRONTENDS_KMP.md)** - Research into Micro-Frontend scalability.
- **[SENIOR_REVIEW_REPORT.md](./reviews/SENIOR_REVIEW_REPORT.md)** - Architectural audit and research assessment.

## 📡 Proactive Observability & Telemetry
Documentation for the built-in self-monitoring capabilities that ensure industrial-grade performance.
- **Jank Detection**: 16ms Slow Intent Monitor.
- **State Size Reporting**: 10KB Memory Bloat Prevention limit.
- **Leak Tracking**: Automated GC tracking with Finalizer and WeakReference.
- **Security-First Logging**: Auto-sanitization of PII (JWTs, API Keys, Passwords).

## 🛠️ Core Systems
Technical research for implementing and extending the core infrastructure.

- **[CORE_MODULES_GUIDE.md](./guides/CORE_MODULES_GUIDE.md)** - Overview of current `:core` research modules.
- **[NETWORK_SYSTEM_GUIDE.md](./guides/NETWORK_SYSTEM_GUIDE.md)** - Ktor configuration research and SSL experiments.
- **[ERROR_SYSTEM_GUIDE.md](./guides/ERROR_SYSTEM_GUIDE.md)** - Research into centralized error normalization.
- **[GRAPHQL_INTEGRATION_GUIDE.md](./guides/GRAPHQL_INTEGRATION_GUIDE.md)** - Experimental support for Apollo GraphQL.
- **[NAVIGATION_MIGRATION_GUIDE.md](./guides/NAVIGATION_MIGRATION_GUIDE.md)** - Research into new navigation patterns.
- **[CIRCUIT_BREAKER_GUIDE.md](./guides/CIRCUIT_BREAKER_GUIDE.md)** - Resilience pattern: state machine, injectable Clock, time-travel testing.
- **[FEATURE_TOGGLE_AB_TESTING_GUIDE.md](./guides/FEATURE_TOGGLE_AB_TESTING_GUIDE.md)** - Feature flags, A/B testing, OverridableFeatureToggleService, Debug Dashboard.
- **[CICD_DEPLOYMENT_GUIDE.md](./guides/CICD_DEPLOYMENT_GUIDE.md)** - CI Quality Gate, Firebase App Distribution, Production deploy via Fastlane.

## 🚀 Development Productivity
Experimental guides for daily research tasks.

- **[QUICK_REFERENCE.md](./QUICK_REFERENCE.md)** - Cheat Sheet for MVI, DI, and current patterns.
- **[CHANGELOG.md](../CHANGELOG.md)** - Development history and versioning research.
- **[SECURITY_RELEASE_CHECKLIST.md](./checklists/SECURITY_RELEASE_CHECKLIST.md)** - Security considerations for alpha phase.
- **[BEST-PRACTICES-CHECKLIST.md](./checklists/BEST-PRACTICES-CHECKLIST.md)** - Research-based coding standards.

## 📚 Playbooks (Research)
- **[1_MVI_Architecture.md](./playbook/1_MVI_Architecture.md)**
- **[2_Security_Engineering.md](./playbook/2_Security_Engineering.md)**
- **[3_Performance_Engineering.md](./playbook/3_Performance_Engineering.md)**
- **[4_Modularization_Strategy.md](./playbook/4_Modularization_Strategy.md)**
- **[5_Networking_Strategy.md](./playbook/5_Networking_Strategy.md)**

## 🔎 Reviews
- **[Phase Reviews](./reviews/)** - Experimental phase-by-phase review reports.
