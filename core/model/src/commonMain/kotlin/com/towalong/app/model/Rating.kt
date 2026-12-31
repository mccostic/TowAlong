package com.towalong.app.model

/** The stars customers have given a company: [total] across [count] tows. */
data class Rating(val count: Int = 0, val total: Int = 0) {
    /** The average in tenths of a star, so 48 is 4.8. Zero while nobody has rated. */
    val tenths: Int get() = if (count == 0) 0 else (total * 10 + count / 2) / count
}
