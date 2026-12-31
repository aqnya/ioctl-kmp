package dev.ioctl

/** Linux `errno` values relevant to `ioctl(2)` (asm-generic numbering). */
object Errno {
    const val EPERM = 1
    const val ENOENT = 2
    const val EINTR = 4
    const val EIO = 5
    const val ENXIO = 6
    const val EBADF = 9
    const val EAGAIN = 11
    const val ENOMEM = 12
    const val EACCES = 13
    const val EFAULT = 14
    const val EBUSY = 16
    const val ENODEV = 19
    const val EINVAL = 22
    const val ENOTTY = 25
    const val ENOSYS = 38
    const val EOVERFLOW = 75
    const val EOPNOTSUPP = 95

    /** Alias of [EAGAIN] on Linux. */
    const val EWOULDBLOCK = EAGAIN

    /** Alias of [EOPNOTSUPP] on Linux. */
    const val ENOTSUP = EOPNOTSUPP

    /** Text for a Linux `errno` value, mirroring `strerror`. */
    fun message(errno: Int): String = when (errno) {
        EPERM -> "Operation not permitted"
        ENOENT -> "No such file or directory"
        EINTR -> "Interrupted system call"
        EIO -> "Input/output error"
        ENXIO -> "No such device or address"
        EBADF -> "Bad file descriptor"
        EAGAIN -> "Resource temporarily unavailable"
        ENOMEM -> "Cannot allocate memory"
        EACCES -> "Permission denied"
        EFAULT -> "Bad address"
        EBUSY -> "Device or resource busy"
        ENODEV -> "No such device"
        EINVAL -> "Invalid argument"
        ENOTTY -> "Inappropriate ioctl for device"
        ENOSYS -> "Function not implemented"
        EOVERFLOW -> "Value too large for defined data type"
        EOPNOTSUPP -> "Operation not supported"
        else -> "Unknown error"
    }
}
