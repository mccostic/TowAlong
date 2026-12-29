package com.towalong.app.feature.drive

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val driveModule = module { viewModelOf(::DriveViewModel) }
