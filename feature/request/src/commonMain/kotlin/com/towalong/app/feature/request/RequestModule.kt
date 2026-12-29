package com.towalong.app.feature.request

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val requestModule = module { viewModelOf(::RequestViewModel) }
