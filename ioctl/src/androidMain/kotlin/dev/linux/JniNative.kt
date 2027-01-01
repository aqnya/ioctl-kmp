package dev.linux

internal object JniNative {
    init {
        System.loadLibrary("ioctl_kmp")
    }

    external fun ioctlNoArg(fd: Int, request: Int): Int

    external fun ioctlInt(fd: Int, request: Int, arg: Int): Int

    external fun ioctlLong(fd: Int, request: Int, arg: Long): Int

    external fun ioctlPointer(fd: Int, request: Int, pointer: Long): Int

    external fun syscall(number: Long, args: LongArray): Long

    external fun lastErrno(): Int

    external fun malloc(size: Long): Long

    external fun free(pointer: Long)

    external fun clear(pointer: Long, size: Long)

    external fun readBytes(
        pointer: Long,
        offset: Long,
        destination: ByteArray,
        destinationOffset: Int,
        length: Int,
    )

    external fun writeBytes(
        pointer: Long,
        offset: Long,
        source: ByteArray,
        sourceOffset: Int,
        length: Int,
    )

    external fun getByte(pointer: Long, offset: Long): Byte

    external fun setByte(pointer: Long, offset: Long, value: Byte)

    external fun getShort(pointer: Long, offset: Long): Short

    external fun setShort(pointer: Long, offset: Long, value: Short)

    external fun getInt(pointer: Long, offset: Long): Int

    external fun setInt(pointer: Long, offset: Long, value: Int)

    external fun getLong(pointer: Long, offset: Long): Long

    external fun setLong(pointer: Long, offset: Long, value: Long)

    external fun getFloat(pointer: Long, offset: Long): Float

    external fun setFloat(pointer: Long, offset: Long, value: Float)

    external fun getDouble(pointer: Long, offset: Long): Double

    external fun setDouble(pointer: Long, offset: Long, value: Double)

    external fun getPointer(pointer: Long, offset: Long): Long

    external fun setPointer(pointer: Long, offset: Long, address: Long)

    external fun pointerSize(): Int
}
