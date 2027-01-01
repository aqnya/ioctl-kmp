package dev.linux

import com.sun.jna.Memory
import com.sun.jna.Pointer

internal actual fun allocateNativeMemory(size: Long): NativeMemoryHandle =
    JnaMemoryHandle(size)

private class JnaMemoryHandle(size: Long) : NativeMemoryHandle {
    // JNA requires a non-zero allocation to return a valid pointer.
    private val memory = Memory(maxOf(size, 1L))
    private var closed = false

    override val address: Long = Pointer.nativeValue(memory)

    override fun clear() {
        checkOpen()
        memory.clear()
    }

    override fun read(offset: Long, destination: ByteArray, destinationOffset: Int, length: Int) {
        checkOpen()
        memory.read(offset, destination, destinationOffset, length)
    }

    override fun write(offset: Long, source: ByteArray, sourceOffset: Int, length: Int) {
        checkOpen()
        memory.write(offset, source, sourceOffset, length)
    }

    override fun getByte(offset: Long): Byte {
        checkOpen()
        return memory.getByte(offset)
    }

    override fun setByte(offset: Long, value: Byte) {
        checkOpen()
        memory.setByte(offset, value)
    }

    override fun getShort(offset: Long): Short {
        checkOpen()
        return memory.getShort(offset)
    }

    override fun setShort(offset: Long, value: Short) {
        checkOpen()
        memory.setShort(offset, value)
    }

    override fun getInt(offset: Long): Int {
        checkOpen()
        return memory.getInt(offset)
    }

    override fun setInt(offset: Long, value: Int) {
        checkOpen()
        memory.setInt(offset, value)
    }

    override fun getLong(offset: Long): Long {
        checkOpen()
        return memory.getLong(offset)
    }

    override fun setLong(offset: Long, value: Long) {
        checkOpen()
        memory.setLong(offset, value)
    }

    override fun getFloat(offset: Long): Float {
        checkOpen()
        return memory.getFloat(offset)
    }

    override fun setFloat(offset: Long, value: Float) {
        checkOpen()
        memory.setFloat(offset, value)
    }

    override fun getDouble(offset: Long): Double {
        checkOpen()
        return memory.getDouble(offset)
    }

    override fun setDouble(offset: Long, value: Double) {
        checkOpen()
        memory.setDouble(offset, value)
    }

    override fun getPointer(offset: Long): Long {
        checkOpen()
        return Pointer.nativeValue(memory.getPointer(offset))
    }

    override fun setPointer(offset: Long, address: Long) {
        checkOpen()
        memory.setPointer(offset, Pointer(address))
    }

    override fun close() {
        if (!closed) {
            closed = true
            memory.close()
        }
    }

    private fun checkOpen() {
        check(!closed) { "NativeMemory is closed" }
    }
}
