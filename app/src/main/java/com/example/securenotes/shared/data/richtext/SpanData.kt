package com.example.securenotes.shared.data.richtext

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Persistent representation of a single formatting span over a character range
 * in the rich content text. All spans share start/end character offsets into
 * the plain text. Polymorphic via [kotlinx.serialization].
 */
@Serializable
sealed class SpanData {
    abstract val start: Int
    abstract val end: Int

    @Serializable
    @SerialName("bold")
    data class Bold(override val start: Int, override val end: Int) : SpanData()

    @Serializable
    @SerialName("italic")
    data class Italic(override val start: Int, override val end: Int) : SpanData()

    @Serializable
    @SerialName("underline")
    data class Underline(override val start: Int, override val end: Int) : SpanData()

    @Serializable
    @SerialName("strike")
    data class Strike(override val start: Int, override val end: Int) : SpanData()

    @Serializable
    @SerialName("color")
    data class Color(
        override val start: Int,
        override val end: Int,
        val argb: Int,
    ) : SpanData()

    @Serializable
    @SerialName("h1")
    data class H1(override val start: Int, override val end: Int) : SpanData()

    @Serializable
    @SerialName("h2")
    data class H2(override val start: Int, override val end: Int) : SpanData()

    @Serializable
    @SerialName("bullet")
    data class Bullet(override val start: Int, override val end: Int) : SpanData()

    @Serializable
    @SerialName("ordered")
    data class Ordered(
        override val start: Int,
        override val end: Int,
        val number: Int,
    ) : SpanData()
}
