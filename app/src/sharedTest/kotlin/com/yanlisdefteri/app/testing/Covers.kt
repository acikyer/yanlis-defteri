package com.yanlisdefteri.app.testing

/** Testin doğruladığı docs/test listelerindeki "Kod" değerleri. */
@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
annotation class Covers(
    vararg val codes: String,
)
