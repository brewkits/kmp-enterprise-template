# KMP Alpha Research Architecture - Research & MVP

Research documentation and MVP demo of the 4-way communication architecture in Kotlin Multiplatform (KMP) - Alpha Research Phase.

## Purpose
This document serves the **research and development** for the KMP base project, including:
1. **Technology Evaluation** → [WHY-USE-KMP-TECH.md](./WHY-USE-KMP-TECH.md) - Comparison and technology assessment
2. **Architecture Overview** → [KMP-VISUAL-GUIDE.md](./KMP-VISUAL-GUIDE.md) - Architecture diagrams and data flow
3. **Deep Dive Theory** → [KMP-ARCHITECTURE-Research Phase.md](./KMP-ARCHITECTURE-Research Phase.md) - Communication patterns and implementation details
4. **Hands-on Demos** → Practical code examples for interop

## Directory Structure
```
doc/architecture/
├── README.md                          Overview guide
├── WHY-USE-KMP-TECH.md                Reasons for using each technology
├── KMP-ARCHITECTURE-Research Phase.md           In-depth theory
├── KMP-VISUAL-GUIDE.md                Diagrams and flowcharts
├── REFERENCES.md                      References and benchmarks
├── CITATION-GUIDE.md                  Guide for citing sources
└── demos/                             Executable demo code
```

## Key Documentation
### 1. Technology Rationale
- Swift Export, K2 Compiler, SKIE - Technology assessment
- 4 directions of communication - Implementation patterns and trade-offs
- Why choosing Koin, Ktor, and Room KMP

### 2. Communication Directions (Demos)
- **Shared → Android**: [Expect/Actual and DI pattern](./demos/shared-to-android/README.md)
- **Android → Shared**: [Using Shared ViewModel from Android](./demos/android-to-shared/README.md)
- **Shared → Swift**: [Kotlin calling iOS native APIs and 3rd-party Swift libraries](./demos/shared-to-swift/README.md)
- **Swift → Shared**: [Using Kotlin code from SwiftUI with Swift Export & SKIE](./demos/swift-to-shared/README.md)

## Troubleshooting / FAQ
### SwiftUI cannot see Kotlin types
Check if Swift Export is enabled in `build.gradle.kts` and ensure the framework is correctly linked in Xcode.

### Memory leak on iOS
Always use `SKIE` to handle Flows and ensure that observers are cancelled when the lifecycle ends.

## References
See [REFERENCES.md](./REFERENCES.md) for full citations and benchmarks.
