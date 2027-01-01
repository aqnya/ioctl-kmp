package dev.linux

/**
 * A native pointer address, independent of any platform FFI library.
 *
 * On JVM and Android this replaces direct use of JNA's `Pointer` type in
 * consumer code.
 */
@JvmInline
value class NativePointer(val address: Long) {
    /** Whether this points to address `0` (`NULL`). */
    val isNull: Boolean get() = address == 0L

    companion object {
        /** The null pointer (`0`). */
        val NULL: NativePointer = NativePointer(0L)

        /** Wraps a raw native address. */
        fun fromAddress(address: Long): NativePointer = NativePointer(address)
    }
}

/**
 * A block of native memory that can be passed to `ioctl(2)` and used to pack
 * or unpack structures.
 *
 * The allocation is owned by this instance and released by [close]. It wraps
 * JNA's `Memory` on the JVM and Android targets so callers do not need to
 * depend on JNA's data types. The contents are not zero-initialized; call
 * [clear] if you need zeroed memory.
 *
 * @param size number of bytes to allocate.
 */
class NativeMemory(size: Long) : AutoCloseable {
    /** Size of the allocation in bytes. */
    val size: Long

    private val handle: NativeMemoryHandle

    init {
        require(size >= 0) { "size must be >= 0: $size" }
        this.size = size
        handle = allocateNativeMemory(size)
    }

    /** Native address of the allocation. */
    val address: Long get() = handle.address

    /** A [NativePointer] referencing the allocation. */
    val pointer: NativePointer get() = NativePointer(handle.address)

    /** Fills the whole allocation with zero bytes. */
    fun clear() = handle.clear()

    /**
     * Copies bytes from native memory into [destination].
     *
     * @param offset byte offset inside this allocation.
     * @param destinationOffset first index written in [destination].
     * @param length number of bytes to copy.
     */
    fun read(
        offset: Long,
        destination: ByteArray,
        destinationOffset: Int = 0,
        length: Int = destination.size - destinationOffset,
    ) {
        requireArrayRange(destination.size, destinationOffset, length)
        requireMemoryRange(offset, length.toLong())
        handle.read(offset, destination, destinationOffset, length)
    }

    /**
     * Copies bytes from [source] into native memory.
     *
     * @param offset byte offset inside this allocation.
     * @param sourceOffset first index read from [source].
     * @param length number of bytes to copy.
     */
    fun write(
        offset: Long,
        source: ByteArray,
        sourceOffset: Int = 0,
        length: Int = source.size - sourceOffset,
    ) {
        requireArrayRange(source.size, sourceOffset, length)
        requireMemoryRange(offset, length.toLong())
        handle.write(offset, source, sourceOffset, length)
    }

    /** Reads [length] bytes at [offset] into a new array. */
    fun readBytes(offset: Long = 0L, length: Int = (size - offset).toInt()): ByteArray {
        requireMemoryRange(offset, length.toLong())
        return ByteArray(length).also { handle.read(offset, it, 0, length) }
    }

    /** Writes [source] at [offset] inside this allocation. */
    fun writeBytes(
        source: ByteArray,
        offset: Long = 0L,
        sourceOffset: Int = 0,
        length: Int = source.size - sourceOffset,
    ) = write(offset, source, sourceOffset, length)

    /** Reads a signed byte at [offset]. */
    fun getByte(offset: Long): Byte {
        requireMemoryRange(offset, 1)
        return handle.getByte(offset)
    }

    /** Writes a signed byte at [offset]. */
    fun setByte(offset: Long, value: Byte) {
        requireMemoryRange(offset, 1)
        handle.setByte(offset, value)
    }

    /** Reads a native-endian 16-bit integer at [offset]. */
    fun getShort(offset: Long): Short {
        requireMemoryRange(offset, 2)
        return handle.getShort(offset)
    }

    /** Writes a native-endian 16-bit integer at [offset]. */
    fun setShort(offset: Long, value: Short) {
        requireMemoryRange(offset, 2)
        handle.setShort(offset, value)
    }

    /** Reads a native-endian 32-bit integer at [offset]. */
    fun getInt(offset: Long): Int {
        requireMemoryRange(offset, 4)
        return handle.getInt(offset)
    }

    /** Writes a native-endian 32-bit integer at [offset]. */
    fun setInt(offset: Long, value: Int) {
        requireMemoryRange(offset, 4)
        handle.setInt(offset, value)
    }

    /** Reads a native-endian 64-bit integer at [offset]. */
    fun getLong(offset: Long): Long {
        requireMemoryRange(offset, 8)
        return handle.getLong(offset)
    }

    /** Writes a native-endian 64-bit integer at [offset]. */
    fun setLong(offset: Long, value: Long) {
        requireMemoryRange(offset, 8)
        handle.setLong(offset, value)
    }

    /** Reads a native-endian 32-bit float at [offset]. */
    fun getFloat(offset: Long): Float {
        requireMemoryRange(offset, 4)
        return handle.getFloat(offset)
    }

    /** Writes a native-endian 32-bit float at [offset]. */
    fun setFloat(offset: Long, value: Float) {
        requireMemoryRange(offset, 4)
        handle.setFloat(offset, value)
    }

    /** Reads a native-endian 64-bit float at [offset]. */
    fun getDouble(offset: Long): Double {
        requireMemoryRange(offset, 8)
        return handle.getDouble(offset)
    }

    /** Writes a native-endian 64-bit float at [offset]. */
    fun setDouble(offset: Long, value: Double) {
        requireMemoryRange(offset, 8)
        handle.setDouble(offset, value)
    }

    /** Reads a pointer-sized value at [offset]. */
    fun getPointer(offset: Long): NativePointer {
        requireMemoryRange(offset, nativePointerSize.toLong())
        return NativePointer(handle.getPointer(offset))
    }

    /** Writes [pointer] as a pointer-sized value at [offset]. */
    fun setPointer(offset: Long, pointer: NativePointer) {
        requireMemoryRange(offset, nativePointerSize.toLong())
        handle.setPointer(offset, pointer.address)
    }

    /** Frees the native allocation. Calling this more than once is a no-op. */
    override fun close() = handle.close()

    private fun requireMemoryRange(offset: Long, length: Long) {
        require(offset >= 0) { "offset must be >= 0: $offset" }
        require(length >= 0) { "length must be >= 0: $length" }
        require(offset <= size - length) {
            "offset=$offset + length=$length exceeds memory size=$size"
        }
    }

    private fun requireArrayRange(arraySize: Int, offset: Int, length: Int) {
        require(offset >= 0) { "offset must be >= 0: $offset" }
        require(length >= 0) { "length must be >= 0: $length" }
        require(offset <= arraySize - length) {
            "offset=$offset + length=$length exceeds array size=$arraySize"
        }
    }
}

internal interface NativeMemoryHandle : AutoCloseable {
    val address: Long

    fun clear()

    fun read(offset: Long, destination: ByteArray, destinationOffset: Int, length: Int)

    fun write(offset: Long, source: ByteArray, sourceOffset: Int, length: Int)

    fun getByte(offset: Long): Byte

    fun setByte(offset: Long, value: Byte)

    fun getShort(offset: Long): Short

    fun setShort(offset: Long, value: Short)

    fun getInt(offset: Long): Int

    fun setInt(offset: Long, value: Int)

    fun getLong(offset: Long): Long

    fun setLong(offset: Long, value: Long)

    fun getFloat(offset: Long): Float

    fun setFloat(offset: Long, value: Float)

    fun getDouble(offset: Long): Double

    fun setDouble(offset: Long, value: Double)

    fun getPointer(offset: Long): Long

    fun setPointer(offset: Long, address: Long)

    override fun close()
}

internal expect fun allocateNativeMemory(size: Long): NativeMemoryHandle
