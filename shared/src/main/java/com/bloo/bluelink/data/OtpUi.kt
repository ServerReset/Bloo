package com.bloo.bluelink.data

/**
 * A pending Kia one-time-code challenge shown over the login form. [sentTo] is the destination
 * the code went to ("EMAIL"/"SMS"), null while still choosing.
 */
data class KiaOtpUi(
    val challenge: KiaAuth.OtpRequired,
    val sentTo: String? = null,
)

/** A pending Canada one-time-code challenge (Canada is email-only, so the code is already sent). */
data class CanadaOtpUi(
    val challenge: CanadaAuth.OtpRequired,
    val brand: Brand,
)
