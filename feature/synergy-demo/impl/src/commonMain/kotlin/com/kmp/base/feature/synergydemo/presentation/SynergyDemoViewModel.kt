package com.kmp.base.feature.synergydemo.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.ui.sdui.SduiComponent
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.delay
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.NetworkClient
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

@Immutable
data class SynergyDemoState(
    val sduiComponent: SduiComponent? = null,
    val liveLogs: List<String> = emptyList(),
    val isSimulatingAvalanche: Boolean = false,
    val fps: Int = 120,
    val heavyDataSize: String = "0 KB"
)

sealed class SynergyDemoSideEffect {
    data class ShowToast(
        val message: String
    ) : SynergyDemoSideEffect()
}

class SynergyDemoViewModel(
    private val networkClient: NetworkClient
) : BaseMviViewModel<SynergyDemoState, SynergyDemoSideEffect>(
        initialState = SynergyDemoState()
    ) {
    fun loadSdui() {
        execute {
            // Giả lập nhận JSON từ Server
            val mockJson = SduiComponent(
                type = "column",
                children = listOf(
                    SduiComponent(type = "text", props = buildJsonObject { put("text", "🚀 Server-Driven UI Header") }),
                    SduiComponent(type = "button", props = buildJsonObject { put("label", "Dynamic Button from Server") })
                )
            )
            reduce { copy(sduiComponent = mockJson) }
        }
    }

    fun simulate401Avalanche() {
        execute {
            reduce { copy(isSimulatingAvalanche = true) }
            launchEffect {
                AppLogger.d("DEMO", "🌊 Starting 401 Avalanche (10 parallel requests)...")

                coroutineScope {
                    // Giả lập 10 request đồng thời nhận lỗi 401
                    // Trong thực tế, bạn sẽ gọi một URL hết hạn.
                    // Ở đây ta minh họa tư duy: NetworkClient.Mutex sẽ chặn đứng việc logout 10 lần.
                    val jobs = (1..10).map { id ->
                        async {
                            try {
                                // Giả lập gọi client có mutex bảo vệ
                                networkClient.getEnvironment()
                                delay(100)
                                "Request $id finished"
                            } catch (e: Exception) {
                                "Request $id failed"
                            }
                        }
                    }
                    jobs.awaitAll()
                }

                execute {
                    reduce { copy(isSimulatingAvalanche = false) }
                    postSideEffect(SynergyDemoSideEffect.ShowToast("Avalanche Contained by Mutex Guard!"))
                }
            }
        }
    }

    fun simulateHeavyParsing() {
        execute {
            reduce { copy(heavyDataSize = "Calculating...") }
            launchEffect {
                // Giả lập parse 10,000 items trên Dispatchers.Default
                val start = kotlin.time.Clock.System
                    .now()
                    .toEpochMilliseconds()
                val data = List(10000) { "Item $it" }.joinToString(",")
                // KMP Base tự động dùng Dispatchers.Default cho safeApiCall
                delay(500)
                val end = kotlin.time.Clock.System
                    .now()
                    .toEpochMilliseconds()

                execute {
                    reduce { copy(heavyDataSize = "Parsed 10k items in ${end - start}ms (Zero-Jank)") }
                }
            }
        }
    }
}
