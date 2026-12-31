package com.towalong.app.firebase

import com.towalong.app.model.Rating

/** `ratings/{providerId}`, which only the countRating Cloud Function writes. */
internal const val RATINGS = "ratings"

internal fun ratingOf(data: Map<String, Any?>?): Rating =
    Rating((data?.get("count") as? Number)?.toInt() ?: 0, (data?.get("total") as? Number)?.toInt() ?: 0)
