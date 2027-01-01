package dev.linux

/** Thrown by [Kernel.check] and the `ioctlOrThrow` overloads. */
class IoctlException(
    val errno: Int,
    message: String = "ioctl failed: ${Errno.message(errno)} (errno=$errno)",
) : RuntimeException(message)
