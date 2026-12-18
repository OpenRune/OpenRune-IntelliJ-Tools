package io.blurite.rscm.annotations

/** Suppresses RSCM interpretation and validation for a string declaration or type use. */
@Target(
    AnnotationTarget.PROPERTY,
    AnnotationTarget.FIELD,
    AnnotationTarget.VALUE_PARAMETER,
    AnnotationTarget.LOCAL_VARIABLE,
    AnnotationTarget.TYPE,
)
@Retention(AnnotationRetention.BINARY)
annotation class RscmIgnore
