package com.oldwomanjosiah.kord

public data class KordConfig(
    val maxChunkSize: Int,
    val initialChunkSize: Int,
    val lineEndings: Lines = Lines.LSP,
) {
    init {
        require(initialChunkSize <= maxChunkSize) { "initialChunkSize must be less than or equal to maxChunkSize" }

        require(maxChunkSize.countOneBits() == 1 && maxChunkSize >= 2) { "maxChunkSize must be a power of 2, and at least 2" }
        require(initialChunkSize.countOneBits() == 1) { "initialChunkSize must be a power of 2" }
    }

    public enum class Lines {
        /**
         * Line counting follow the LSP specification, where line ending are one of `\n`, `\r\n`, or `\r`. This is the default behavior.
         */
        LSP,
    }

    internal fun shouldCombineCopying(
        leftLength: Int,
        rightLength: Int,
    ) = minOf(leftLength, rightLength) * 4 <= maxChunkSize && leftLength + rightLength <= maxChunkSize * 3 / 4

    public companion object {
        public val Default: KordConfig = KordConfig(
            maxChunkSize = 1024,
            initialChunkSize = 32,
        )
    }
}
