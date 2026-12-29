package com.towalong.app.feature.account

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val accountModule = module { viewModelOf(::AccountViewModel) }
