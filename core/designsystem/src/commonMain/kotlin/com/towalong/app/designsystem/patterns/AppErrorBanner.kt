package com.towalong.app.designsystem.patterns

import androidx.compose.runtime.Composable
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.model.AppError
import com.towalong.app.model.Problem
import com.towalong.app.model.TowRequest
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * Says what went wrong in a banner at the top. Where the same error can come again without anything else
 * changing, use [onDismiss] to clear it, or it will not be said twice.
 */
@Composable
fun AppErrorBanner(error: AppError?, onDismiss: () -> Unit = {}) {
    TowAlongBanner(error?.message(), onDismiss, tone = Tone.Danger)
}

@Composable
fun AppError.message(): String = when (this) {
    AppError.Network -> stringResource(Res.string.error_network)
    AppError.SignedOut -> stringResource(Res.string.error_signed_out)
    AppError.NotAllowed -> stringResource(Res.string.error_not_allowed)
    AppError.Conflict -> stringResource(Res.string.error_conflict)
    is AppError.Invalid -> problem.message()
    is AppError.Unexpected -> stringResource(Res.string.error_unexpected)
}

@Composable
private fun Problem.message(): String = when (this) {
    Problem.CODE_LENGTH -> stringResource(Res.string.error_code_length, CODE_DIGITS)
    Problem.TOO_MANY_PHOTOS -> stringResource(Res.string.error_too_many_photos, TowRequest.MAX_PHOTOS)
    Problem.BAD_PHONE -> stringResource(Res.string.error_bad_phone)
    Problem.WRONG_CODE -> stringResource(Res.string.error_wrong_code)
    Problem.CODE_EXPIRED -> stringResource(Res.string.error_code_expired)
    Problem.TOO_MANY_REQUESTS -> stringResource(Res.string.error_too_many_requests)
    Problem.REGION_BLOCKED -> stringResource(Res.string.error_region_blocked)
    Problem.TEXTS_NOT_ENABLED -> stringResource(Res.string.error_texts_not_enabled)
    Problem.SIGN_IN_NOT_SET_UP -> stringResource(Res.string.error_sign_in_not_set_up)
    Problem.NO_GOOGLE_ACCOUNT -> stringResource(Res.string.error_no_google_account)
    Problem.ASK_FOR_CODE -> stringResource(Res.string.error_ask_for_code)
    Problem.MISSING_DOCUMENTS -> stringResource(Res.string.error_missing_documents)
    Problem.SAME_PLACES -> stringResource(Res.string.error_same_places)
    Problem.SAME_PICKUP -> stringResource(Res.string.error_same_pickup)
    Problem.RATING_OUT_OF_RANGE -> stringResource(Res.string.error_rating)
    Problem.PRICE_OUT_OF_RANGE -> stringResource(Res.string.error_price)
    Problem.BUSY -> stringResource(Res.string.error_busy)
    Problem.NOT_A_PHOTO -> stringResource(Res.string.error_not_photo)
    Problem.NOT_A_PHOTO_OR_PDF -> stringResource(Res.string.error_not_photo_or_pdf)
    Problem.EMPTY_FILE -> stringResource(Res.string.error_empty_file)
    Problem.FILE_TOO_BIG -> stringResource(Res.string.error_file_too_big)
    Problem.TIME_PASSED -> stringResource(Res.string.error_time_passed)
    Problem.NO_ROUTE -> stringResource(Res.string.error_no_route)
    Problem.LOCATION_DENIED -> stringResource(Res.string.error_location_denied)
    Problem.LOCATION_DENIED_IN_SETTINGS -> stringResource(Res.string.error_location_denied_settings)
    Problem.LOCATION_UNAVAILABLE -> stringResource(Res.string.error_location_unavailable)
}

/** How many digits a texted code has. */
private const val CODE_DIGITS = 6
