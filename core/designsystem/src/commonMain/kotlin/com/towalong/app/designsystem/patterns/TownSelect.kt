package com.towalong.app.designsystem.patterns

import androidx.compose.runtime.Composable
import com.towalong.app.designsystem.components.TowAlongSelect
import com.towalong.app.model.Place
import com.towalong.app.model.RoadNetwork
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Composable
fun TownSelect(label: String, selected: Place?, onSelect: (Place) -> Unit) =
    TowAlongSelect(label, RoadNetwork.towns, selected, { it.name }, onSelect, placeholder = stringResource(Res.string.choose_town))
