package dev.linux

internal actual fun nativeIoctlNoArg(fd: Int, request: Int): Int =
    JniNative.ioctlNoArg(fd, request)

internal actual fun nativeIoctlInt(fd: Int, request: Int, arg: Int): Int =
    JniNative.ioctlInt(fd, request, arg)

internal actual fun nativeIoctlLong(fd: Int, request: Int, arg: Long): Int =
    JniNative.ioctlLong(fd, request, arg)

internal actual fun nativeIoctlBuffer(
    fd: Int,
    request: Int,
    arg: ByteArray,
    offset: Int,
    length: Int,
): Int {
    val buffer = NativeMemory(maxOf(length, 1).toLong())
    try {
        if (length > 0) buffer.write(0, arg, offset, length)
        val rc = nativeIoctlPointer(fd, request, buffer.pointer)
        if (rc >= 0 && length > 0) buffer.read(0, arg, offset, length)
        return rc
    } finally {
        buffer.close()
    }
}

internal actual fun nativeIoctlPointer(
    fd: Int,
    request: Int,
    pointer: NativePointer,
): Int = JniNative.ioctlPointer(fd, request, pointer.address)

internal actual val nativePointerSize: Int
    get() = JniNative.pointerSize()

internal actual fun nativeSyscall(number: Long, args: LongArray): Long =
    JniNative.syscall(number, args)

internal actual fun nativeErrno(): Int = JniNative.lastErrno()
