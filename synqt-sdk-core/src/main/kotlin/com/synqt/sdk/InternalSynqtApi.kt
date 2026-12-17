package com.synqt.sdk

/**
 * For SYNQT's own modules: the payment sheet (synqt-android-ui) and the add-ons built on it. Apps don't need it, and it
 * may change in any release. Its users opt in with `@OptIn(InternalSynqtApi::class)`.
 */
@RequiresOptIn(message = "For SYNQT's own modules (the payment sheet and add-ons), not for apps.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.CONSTRUCTOR)
public annotation class InternalSynqtApi
