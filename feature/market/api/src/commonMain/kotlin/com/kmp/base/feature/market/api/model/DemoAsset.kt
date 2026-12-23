package com.kmp.base.feature.market.api.model

/**
 * One instrument of the demo backend's catalogue.
 *
 * Every company here is invented, so screenshots, store listings and white-label builds made
 * from the template carry no third-party trademark. Tickers are only plausible-looking codes.
 * Bitcoin, Ether and gold are generic asset classes rather than companies.
 */
public data class DemoAsset(
    val symbol: String,
    val name: String,
    val referencePrice: Double,
)

/** The demo catalogue shared by the market stream and the sample portfolio. */
public object DemoAssets {
    public val all: List<DemoAsset> = listOf(
        DemoAsset("HLXR", "Helix Robotics", 184.20),
        DemoAsset("QBIT", "Quanta Bit Labs", 421.00),
        DemoAsset("NRVA", "Norvale Energy", 96.40),
        DemoAsset("VSTA", "Vesta Aerospace", 312.70),
        DemoAsset("MRDN", "Meridian Health", 142.90),
        DemoAsset("LMNP", "Luminous Payments", 198.00),
        DemoAsset("ARBM", "Arbor Mobility", 244.00),
        DemoAsset("ORCF", "Orchard Foods", 58.30),
        DemoAsset("SLNG", "Solenne Grid", 73.10),
        DemoAsset("KLPW", "Kelpwave Materials", 27.60),
        DemoAsset("TSY50", "Tessly 50 Index", 1024.00),
        DemoAsset("BTC", "Bitcoin", 64200.00),
        DemoAsset("ETH", "Ether", 3450.00),
        DemoAsset("XAU", "Gold (troy oz)", 2380.00),
        DemoAsset("EURC", "Euro cash", 1.08),
    )

    public fun bySymbol(symbol: String): DemoAsset = all.first { it.symbol == symbol }
}
