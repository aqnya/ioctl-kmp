package dev.linux

internal actual fun allocateNativeMemory(size: Long): NativeMemoryHandle =
    JniMemoryHandle(size)

private class JniMemoryHandle(private val size: Long) : NativeMemoryHandle {
    private val pointer: Long = JniNative.malloc(size)
    private var closed = false

    init {
        if (pointer == 0L) {
            throw OutOfMemoryError("Failed to allocate $size bytes of native memory")
        }
    }

    override val address: Long get() = pointer

    override fun clear() {
        checkOpen()
        JniNative.clear(pointer, size)
    }

    override fun read(offset: Long, destination: ByteArray, destinationOffset: Int, length: Int) {
        checkOpen()
        JniNative.readBytes(pointer, offset, destination, destinationOffset, length)
    }

    override fun write(offset: Long, source: ByteArray, sourceOffset: Int, length: Int) {
        checkOpen()
        JniNative.writeBytes(pointer, offset, source, sourceOffset, length)
    }

    override fun getByte(offset: Long): Byte {
        checkOpen()
        return JniNative.getByte(pointer, offset)
    }

    override fun setByte(offset: Long, value: Byte) {
        checkOpen()
        JniNative.setByte(pointer, offset, value)
    }

    override fun getShort(offset: Long): Short {
        checkOpen()
        return JniNative.getShort(pointer, offset)
    }

    override fun setShort(offset: Long, value: Short) {
        checkOpen()
        JniNative.setShort(pointer, offset, value)
    }

    override fun getInt(offset: Long): Int {
        checkOpen()
        return JniNative.getInt(pointer, offset)
    }

    override fun setInt(offset: Long, value: Int) {
        checkOpen()
        JniNative.setInt(pointer, offset, value)
    }

    override fun getLong(offset: Long): Long {
        checkOpen()
        return JniNative.getLong(pointer, offset)
    }

    override fun setLong(offset: Long, value: Long) {
        checkOpen()
        JniNative.setLong(pointer, offset, value)
    }

    override fun getFloat(offset: Long): Float {
        checkOpen()
        return JniNative.getFloat(pointer, offset)
    }

    override fun setFloat(offset: Long, value: Float) {
        checkOpen()
        JniNative.setFloat(pointer, offset, value)
    }

    override fun getDouble(offset: Long): Double {
        checkOpen()
        return JniNative.getDouble(pointer, offset)
    }

    override fun setDouble(offset: Long, value: Double) {
        checkOpen()
        JniNative.setDouble(pointer, offset, value)
    }

    override fun getPointer(offset: Long): Long {
        checkOpen()
        return JniNative.getPointer(pointer, offset)
    }

    override fun setPointer(offset: Long, address: Long) {
        checkOpen()
        JniNative.setPointer(pointer, offset, address)
    }

    override fun close() {
        if (!closed) {
            closed = true
            JniNative.free(pointer)
        }
    }

    private fun checkOpen() {
        check(!closed) { "NativeMemory is closed" }
    }
}
