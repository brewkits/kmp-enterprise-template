package com.kmp.base.core.ui.interop

/**
 * ## Compose Multiplatform on iOS — Performance Trade-off & SwiftUI Fallback Guide
 *
 * ### The Trade-off
 * Compose Multiplatform renders on iOS using Skia/Metal (not UIKit Native). This is excellent
 * for 90%+ of screens, but introduces performance risks for:
 *  - Lazy lists with 1,000+ items containing large images (Skia rendering overhead)
 *  - Complex animated text fields / IME handling (keyboard layout differences)
 *  - Custom Canvas-heavy animations at 120fps on ProMotion displays
 *
 * ### When to Fall Back to SwiftUI
 * Monitor these signals in production (use Xcode Instruments → Core Animation):
 *  - Sustained <50fps during scroll on iPad/iPhone 14+ (expected: 60-120fps)
 *  - Text field cursor/autocorrect behaves differently from native iOS
 *  - Memory usage >200MB on a simple list screen
 *
 * ### How to add a SwiftUI Fallback (KMP Interop)
 *
 * **Step 1:** In your iOS Xcode project, create a SwiftUI View:
 * ```swift
 * // HighPerformanceListView.swift
 * import SwiftUI
 * struct NativeListView: View {
 *     var items: [String]
 *     var body: some View {
 *         List(items, id: \.self) { item in Text(item) }
 *     }
 * }
 * ```
 *
 * **Step 2:** Expose it to Compose via `UIKitView`:
 * ```kotlin
 * // In your commonMain or iosMain screen
 * @Composable
 * expect fun NativeListFallback(items: List<String>)
 *
 * // iosMain actual:
 * @Composable
 * actual fun NativeListFallback(items: List<String>) {
 *     UIKitView(
 *         factory = {
 *             val controller = UIHostingController(rootView: NativeListView(items: items))
 *             controller.view
 *         },
 *         modifier = Modifier.fillMaxSize()
 *     )
 * }
 *
 * // androidMain actual: just use the Compose LazyColumn directly
 * @Composable
 * actual fun NativeListFallback(items: List<String>) {
 *     LazyColumn { items(items) { Text(it) } }
 * }
 * ```
 *
 * ### Design Principle
 * The KMP/CMP architecture of this project is designed to support this pattern:
 * - Business logic (ViewModel, Repository) stays 100% shared.
 * - Only the View layer (Composable) has a platform-specific fallback.
 * - The `:feature:<name>:api` contract remains unchanged.
 *
 * This is the "escape hatch" that makes KMP enterprise-grade. Use it surgically,
 * not as a default — every SwiftUI fallback is a screen you now maintain twice.
 */
@Suppress("unused")
object ComposeIosInteropGuide
