package com.kmp.base.feature.portfolio.data.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.feature.portfolio.api.model.PortfolioAsset
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable

/** `GET /v1/portfolio`: see doc/backend/openapi.yaml. Amounts are integer minor units. */
@Serializable
internal data class PortfolioDto(
    val currency: String,
    val cashMinor: Long,
    val dailyChangeMinor: Long,
    val dailyChangePercent: Double,
    val holdings: List<HoldingDto>,
)

@Serializable
internal data class HoldingDto(
    val symbol: String,
    val name: String,
    val quantity: Double,
    val averagePriceMinor: Long,
    val priceMinor: Long,
)

/** The user's holdings from the backend, at the backend's prices. */
class RemotePortfolioRepository(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    circuitBreaker: CircuitBreaker? = null,
    private val retryAfterMs: Long = RETRY_AFTER_MS,
) : BaseRemoteDataSource(networkClient, errorNormalizer, circuitBreaker = circuitBreaker),
    PortfolioRepository {
    /** Keeps trying after a failure: its readers collect once, for as long as they are on screen. */
    override fun getPortfolio(): Flow<DataResult<PortfolioInfo>> =
        flow {
            emit(DataResult.Loading)
            while (true) {
                val result = get<PortfolioDto>(PATH)
                val dto = (result as? NetworkResult.Success)?.data
                if (dto != null) {
                    emit(DataResult.Success(dto.toDomain()))
                    return@flow
                }
                val error = (result as? NetworkResult.Error)?.apiError
                emit(DataResult.Error(error ?: ApiError(messageKey = "error_generic")))
                delay(retryAfterMs)
            }
        }

    private companion object {
        const val PATH = "/v1/portfolio"
        const val RETRY_AFTER_MS = 15_000L
    }
}

internal fun PortfolioDto.toDomain(): PortfolioInfo {
    val unit = Currency(currency)
    val cash = Money(cashMinor, unit)
    val assets = holdings.map {
        PortfolioAsset(
            symbol = it.symbol,
            name = it.name,
            quantity = it.quantity,
            averagePrice = Money(it.averagePriceMinor, unit),
            currentPrice = Money(it.priceMinor, unit),
        )
    }
    return PortfolioInfo(
        totalBalance = assets.fold(cash) { sum, asset -> sum + asset.totalValue },
        availableCash = cash,
        dailyChange = Money(dailyChangeMinor, unit),
        dailyChangePercent = dailyChangePercent,
        assets = assets.toImmutableList(),
    )
}
