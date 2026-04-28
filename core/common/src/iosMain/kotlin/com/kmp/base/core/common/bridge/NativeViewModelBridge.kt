package com.kmp.base.core.common.bridge

import com.kmp.base.core.common.mvi.Clearable
import org.koin.core.component.KoinComponent
import org.koin.mp.KoinPlatform
import org.koin.core.parameter.parametersOf
import kotlin.reflect.KClass

/**
 * NativeViewModelBridge: The "Gold Bridge" for iOS/Native developers.
 *
 * Allows Swift developers to resolve any ViewModel registered in Koin
 * without dealing with Koin's internal configuration.
 *
 * IMPORTANT — Memory Leak Prevention:
 * Unlike Compose's ViewModelStoreOwner (which auto-clears on navigation),
 * ViewModels resolved via this bridge are NOT automatically cleared when the
 * Swift UIViewController is deallocated. You MUST call [clearViewModel] from
 * your UIViewController's deinit or viewDidDisappear to stop coroutines and
 * prevent memory leaks.
 *
 * Usage in Swift:
 * ```swift
 * class MyViewController: UIViewController {
 *     private lazy var vm = NativeViewModelBridge.shared.getViewModel(LoginViewModel.self)
 *
 *     deinit {
 *         NativeViewModelBridge.shared.clearViewModel(vm)
 *     }
 * }
 * ```
 */
object NativeViewModelBridge : KoinComponent {
    fun <T : Any> getViewModel(clazz: KClass<T>): T {
        return KoinPlatform.getKoin().get(clazz)
    }

    fun <T : Any> getViewModelWithParams(
        clazz: KClass<T>,
        params: List<Any>
    ): T {
        return KoinPlatform.getKoin().get(clazz) { parametersOf(*params.toTypedArray()) }
    }

    /**
     * Clears [viewModel]'s coroutine scope and internal resources.
     * Call from your Swift UIViewController's deinit or viewDidDisappear.
     *
     * All ViewModels extending [BaseMviViewModel] implement [Clearable], so this will
     * always succeed for first-party ViewModels.
     */
    fun clearViewModel(viewModel: Any) {
        (viewModel as? Clearable)?.clear()
    }
}
