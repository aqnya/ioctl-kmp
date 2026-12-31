package dev.ioctl

internal expect fun nativeIoctlNoArg(fd: Int, request: Int): Int

internal expect fun nativeIoctlInt(fd: Int, request: Int, arg: Int): Int

internal expect fun nativeIoctlLong(fd: Int, request: Int, arg: Long): Int

internal expect fun nativeIoctlBuffer(
    fd: Int,
    request: Int,
    arg: ByteArray,
    offset: Int,
    length: Int,
): Int

internal expect fun nativeErrno(): Int
