package ca.cgagnier.wlednativeandroid.service.ble

/**
 * Reassembles one characteristic's notifications into [BleMessage]s.
 *
 * Use one assembler per characteristic. Not thread-safe: feed it from a single collector.
 */
class BleMessageAssembler {

    private var status = 0
    private var hasHeaderLines = false
    private var buffer: ByteArray? = null
    private var filled = 0

    /** Adds one notification and reports whether it completed a message. */
    fun accept(chunk: ByteArray): ChunkResult {
        if (chunk.isEmpty()) return ChunkResult.Ignored(IgnoreReason.EMPTY)
        val flags = chunk[0].toInt() and BYTE_MASK
        val bodyStart: Int
        if (flags and BleProtocol.FLAG_FIRST != 0) {
            // A new message always replaces an unfinished one (the board cancelled or the link restarted)
            reset()
            if (chunk.size <
                BleProtocol.FIRST_CHUNK_HEADER_LENGTH
            ) {
                return ChunkResult.Ignored(IgnoreReason.SHORT_HEADER)
            }
            val length = readUInt32(chunk, LENGTH_OFFSET)
            if (length > BleProtocol.MAX_MESSAGE_LENGTH) return ChunkResult.Ignored(IgnoreReason.TOO_LONG)
            status = readUInt16(chunk, STATUS_OFFSET)
            hasHeaderLines = flags and BleProtocol.FLAG_META != 0
            buffer = ByteArray(length.toInt())
            bodyStart = BleProtocol.FIRST_CHUNK_HEADER_LENGTH
        } else {
            if (buffer == null) return ChunkResult.Ignored(IgnoreReason.OUTSIDE_MESSAGE)
            bodyStart = 1
        }
        return appendBody(chunk, bodyStart, isLast = flags and BleProtocol.FLAG_LAST != 0)
    }

    private fun appendBody(chunk: ByteArray, bodyStart: Int, isLast: Boolean): ChunkResult {
        val target = buffer ?: return ChunkResult.Ignored(IgnoreReason.OUTSIDE_MESSAGE)
        val count = chunk.size - bodyStart
        if (filled + count > target.size) {
            reset()
            return ChunkResult.Ignored(IgnoreReason.LENGTH_MISMATCH)
        }
        chunk.copyInto(target, destinationOffset = filled, startIndex = bodyStart)
        filled += count
        if (!isLast) return ChunkResult.Incomplete
        val result = when {
            filled != target.size -> ChunkResult.Ignored(IgnoreReason.LENGTH_MISMATCH)
            hasHeaderLines -> splitHeaderLines(target)
            else -> ChunkResult.Complete(BleMessage(status, target))
        }
        reset()
        return result
    }

    /** `Name: value` lines up to the first empty line become the headers; the rest is the content. */
    private fun splitHeaderLines(bytes: ByteArray): ChunkResult {
        val headers = mutableMapOf<String, String>()
        var lineStart = 0
        while (true) {
            val lineEnd = indexOfNewline(bytes, lineStart) ?: return ChunkResult.Ignored(IgnoreReason.BAD_HEADER_LINES)
            if (lineEnd == lineStart) break
            val line = bytes.decodeToString(lineStart, lineEnd)
            val colon = line.indexOf(':')
            if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
            lineStart = lineEnd + 1
        }
        return ChunkResult.Complete(BleMessage(status, bytes.copyOfRange(lineStart + 1, bytes.size), headers))
    }

    private fun indexOfNewline(bytes: ByteArray, from: Int): Int? =
        (from until bytes.size).firstOrNull { bytes[it] == NEWLINE }

    private fun reset() {
        status = 0
        hasHeaderLines = false
        buffer = null
        filled = 0
    }

    private fun readUInt16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and BYTE_MASK) or ((bytes[offset + 1].toInt() and BYTE_MASK) shl BITS_PER_BYTE)

    private fun readUInt32(bytes: ByteArray, offset: Int): Long {
        var value = 0L
        for (i in UINT32_BYTES - 1 downTo 0) {
            value = (value shl BITS_PER_BYTE) or (bytes[offset + i].toLong() and BYTE_MASK.toLong())
        }
        return value
    }

    private companion object {
        const val BYTE_MASK = 0xFF
        const val BITS_PER_BYTE = 8
        const val UINT32_BYTES = 4
        const val STATUS_OFFSET = 1
        const val LENGTH_OFFSET = 3
        const val NEWLINE = '\n'.code.toByte()
    }
}

/** Outcome of [BleMessageAssembler.accept]. */
sealed interface ChunkResult {
    /** The chunk finished a message. */
    class Complete(val message: BleMessage) : ChunkResult

    /** The chunk was added; more are expected. */
    data object Incomplete : ChunkResult

    /** The chunk was dropped; any unfinished message was discarded where the reason says so. */
    data class Ignored(val reason: IgnoreReason) : ChunkResult
}

enum class IgnoreReason {
    /** A zero-length notification. */
    EMPTY,

    /** A first chunk shorter than the 7-byte header. */
    SHORT_HEADER,

    /** A first chunk declaring more than [BleProtocol.MAX_MESSAGE_LENGTH] bytes. */
    TOO_LONG,

    /** A continuation chunk with no message in progress (e.g. sent before the subscription was active). */
    OUTSIDE_MESSAGE,

    /** The chunks added up to more or less than the declared length; the message was discarded. */
    LENGTH_MISMATCH,

    /** Header lines ([BleProtocol.FLAG_META]) without the empty line that ends them; the message was discarded. */
    BAD_HEADER_LINES,
}
