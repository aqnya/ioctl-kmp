package dev.linux

/**
 * Direct Linux `ioctl(2)` and `syscall(2)` access.
 *
 * The `request` argument is the raw 32-bit command produced by the Linux `_IOC`
 * macros (see [IoctlRequest]). It is passed to libc as an `unsigned long`.
 *
 * Each call returns the raw libc result: `0` (or a positive driver result) on
 * success and `-1` on failure. After a failure, [errno] holds the error code
 * for the calling thread; after a success it is reset to `0`.
 *
 * All overloads are thread-safe. Native libraries are loaded lazily.
 */
object Kernel {
    /**
     * `ioctl(fd, request)` for commands that take no argument.
     *
     * @return result of the native call (`-1` on failure).
     */
    fun ioctl(fd: Int, request: Int): Int = nativeIoctlNoArg(fd, request)

    /**
     * `ioctl(fd, request, arg)` where `arg` is passed by value as a
     * zero-extended 32-bit integer.
     *
     * Do not use this overload when the driver expects a pointer; use the
     * [ByteArray] overload for `_IOR`/`_IOW`/`_IOWR` commands instead.
     *
     * @return result of the native call (`-1` on failure).
     */
    fun ioctl(fd: Int, request: Int, arg: Int): Int =
        nativeIoctlInt(fd, request, arg)

    /**
     * `ioctl(fd, request, arg)` where `arg` is passed by value as a native
     * word (`unsigned long`: 64-bit on 64-bit ABIs, 32-bit on 32-bit ABIs).
     *
     * Do not use this overload when the driver expects a pointer; use the
     * [ByteArray] overload for `_IOR`/`_IOW`/`_IOWR` commands instead.
     *
     * @return result of the native call (`-1` on failure).
     */
    fun ioctl(fd: Int, request: Int, arg: Long): Int =
        nativeIoctlLong(fd, request, arg)

    /**
     * `ioctl(fd, request, arg)` where `arg` is a pointer to a caller buffer
     * (the usual `_IOR`/`_IOW`/`_IOWR` case).
     *
     * `arg[offset until offset + length]` is copied into native memory before
     * the call. On success the same range is copied back from native memory.
     * On failure the array is left untouched.
     *
     * @param offset first byte of [arg] used as the native buffer.
     * @param length number of bytes in the native buffer.
     * @return result of the native call (`-1` on failure).
     * @throws IllegalArgumentException if `offset`/`length` are out of bounds.
     */
    fun ioctl(
        fd: Int,
        request: Int,
        arg: ByteArray,
        offset: Int = 0,
        length: Int = arg.size - offset,
    ): Int {
        requireBufferBounds(arg.size, offset, length)
        return nativeIoctlBuffer(fd, request, arg, offset, length)
    }

    /**
     * `ioctl(fd, request, arg)` where `arg` points to a [NativeMemory]
     * allocation. Native memory is passed directly to the kernel without
     * copying, so changes made by the driver are immediately visible through
     * the allocation.
     *
     * @return result of the native call (`-1` on failure).
     */
    fun ioctl(fd: Int, request: Int, arg: NativeMemory): Int =
        ioctl(fd, request, arg.pointer)

    /**
     * `ioctl(fd, request, arg)` where `arg` is a raw [NativePointer].
     *
     * @return result of the native call (`-1` on failure).
     */
    fun ioctl(fd: Int, request: Int, arg: NativePointer): Int =
        nativeIoctlPointer(fd, request, arg)

    /**
     * Invokes Linux syscall [number] with up to six register-sized [args].
     *
     * Arguments are passed by value as native words (`long`), matching the
     * Linux syscall ABI. Syscall numbers are architecture-specific.
     *
     * @return raw libc result: non-negative on success, `-1` on failure.
     * @throws IllegalArgumentException if more than six arguments are passed.
     */
    fun syscall(number: Long, vararg args: Long): Long {
        require(args.size <= 6) { "syscall supports at most 6 arguments: ${args.size}" }
        return nativeSyscall(number, args)
    }

    /** Like [ioctl], but throws [IoctlException] when the native call fails. */
    fun ioctlOrThrow(fd: Int, request: Int): Int =
        check(ioctl(fd, request), fd, request)

    /** Like [ioctl], but throws [IoctlException] when the native call fails. */
    fun ioctlOrThrow(fd: Int, request: Int, arg: Int): Int =
        check(ioctl(fd, request, arg), fd, request)

    /** Like [ioctl], but throws [IoctlException] when the native call fails. */
    fun ioctlOrThrow(fd: Int, request: Int, arg: Long): Int =
        check(ioctl(fd, request, arg), fd, request)

    /** Like [ioctl], but throws [IoctlException] when the native call fails. */
    fun ioctlOrThrow(
        fd: Int,
        request: Int,
        arg: ByteArray,
        offset: Int = 0,
        length: Int = arg.size - offset,
    ): Int = check(ioctl(fd, request, arg, offset, length), fd, request)

    /** Like [ioctl], but throws [IoctlException] when the native call fails. */
    fun ioctlOrThrow(fd: Int, request: Int, arg: NativeMemory): Int =
        check(ioctl(fd, request, arg), fd, request)

    /** Like [ioctl], but throws [IoctlException] when the native call fails. */
    fun ioctlOrThrow(fd: Int, request: Int, arg: NativePointer): Int =
        check(ioctl(fd, request, arg), fd, request)

    /**
     * Error code (`errno`) produced by the most recent failed [ioctl] or
     * [syscall] call on the current thread. `0` after a successful call.
     */
    fun errno(): Int = nativeErrno()

    /** Human-readable message for a Linux `errno` value. */
    fun strerror(errno: Int): String = Errno.message(errno)

    /**
     * Returns [result] unchanged if it is non-negative, otherwise throws an
     * [IoctlException] carrying [errno]. Useful when wrapping calls that are
     * not already covered by `ioctlOrThrow`.
     */
    fun check(result: Int, fd: Int = -1, request: Int = 0): Int {
        if (result < 0) {
            val error = errno()
            val requestHex = request.toLong().and(0xFFFFFFFFL).toString(16)
            throw IoctlException(
                error,
                "ioctl(fd=$fd, request=0x$requestHex) failed: " +
                    "${Errno.message(error)} (errno=$error)",
            )
        }
        return result
    }
}

internal fun requireBufferBounds(size: Int, offset: Int, length: Int) {
    require(offset >= 0) { "offset must be >= 0: $offset" }
    require(length >= 0) { "length must be >= 0: $length" }
    require(offset <= size - length) {
        "offset=$offset + length=$length exceeds array size=$size"
    }
}
