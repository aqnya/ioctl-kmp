package dev.linux

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import java.lang.ThreadLocal

/**
 * JNA-backed implementation shared by the JVM and Android targets.
 *
 * `ioctl(2)` is variadic, so every value argument is passed as a native word
 * (`NativeLong`, i.e. `unsigned long` on the target ABI) and buffers are
 * passed as `Pointer`. The `_IOC` request is zero-extended to 32 bits so
 * negative Kotlin `Int` constants keep their unsigned bit pattern.
 */
private interface LibC : Library {
    fun ioctl(fd: Int, request: NativeLong, vararg args: Any?): Int
    fun syscall(number: NativeLong, vararg args: Any?): NativeLong
}

private val libc: LibC by lazy { Native.load("c", LibC::class.java) }

private val lastErrno: ThreadLocal<Int> = ThreadLocal.withInitial { 0 }

private fun requestWord(request: Int): NativeLong =
    NativeLong(request.toLong() and 0xFFFFFFFFL)

private fun capture(rc: Int): Int {
    // JNA keeps the errno of the native call, but does not clear it on success.
    lastErrno.set(if (rc < 0) Native.getLastError() else 0)
    return rc
}

private fun capture(rc: Long): Long {
    lastErrno.set(if (rc < 0) Native.getLastError() else 0)
    return rc
}

internal actual fun nativeIoctlNoArg(fd: Int, request: Int): Int =
    capture(libc.ioctl(fd, requestWord(request)))

internal actual fun nativeIoctlInt(fd: Int, request: Int, arg: Int): Int =
    capture(libc.ioctl(fd, requestWord(request), NativeLong(arg.toLong() and 0xFFFFFFFFL)))

internal actual fun nativeIoctlLong(fd: Int, request: Int, arg: Long): Int =
    capture(libc.ioctl(fd, requestWord(request), NativeLong(arg)))

internal actual fun nativeIoctlBuffer(
    fd: Int,
    request: Int,
    arg: ByteArray,
    offset: Int,
    length: Int,
): Int {
    // JNA's Memory must not be empty; a 1-byte allocation still yields a valid pointer.
    val buffer = Memory(maxOf(length, 1).toLong())
    try {
        if (length > 0) buffer.write(0, arg, offset, length)
        val rc = capture(libc.ioctl(fd, requestWord(request), buffer))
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
): Int = capture(libc.ioctl(fd, requestWord(request), Pointer(pointer.address)))

internal actual val nativePointerSize: Int = Native.POINTER_SIZE

internal actual fun nativeSyscall(number: Long, args: LongArray): Long {
    val nativeArgs = Array<Any?>(args.size) { NativeLong(args[it]) }
    return capture(libc.syscall(NativeLong(number), *nativeArgs).toLong())
}

internal actual fun nativeErrno(): Int = lastErrno.get() ?: 0
