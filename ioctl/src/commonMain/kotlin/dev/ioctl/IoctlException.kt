package dev.ioctl

/** Thrown by [Ioctl.check] and the `ioctlOrThrow` overloads. */
class IoctlException(
    val errno: Int,
    message: String = "ioctl failed: ${Errno.message(errno)} (errno=$errno)",
) : RuntimeException(message)
