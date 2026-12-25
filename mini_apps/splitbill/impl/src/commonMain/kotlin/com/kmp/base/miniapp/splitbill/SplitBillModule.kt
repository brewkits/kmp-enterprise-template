package com.kmp.base.miniapp.splitbill

import com.kmp.base.core.miniapp.api.MiniApp
import org.koin.core.qualifier.named
import org.koin.dsl.module

val splitBillModule = module {
    single<MiniApp>(named("splitbill")) { SplitBillMiniApp() }
}
