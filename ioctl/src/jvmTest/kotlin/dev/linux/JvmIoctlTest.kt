package dev.linux

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLong
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private interface TestLibC : Library {
    fun open(path: String, flags: Int): Int
    fun close(fd: Int): Int
    fun pipe(fds: IntArray): Int
    fun write(fd: Int, buf: ByteArray, count: Int): Int
    fun ioctl(fd: Int, request: NativeLong, vararg args: Any?): Int
}

class JvmIoctlTest {
    private val libc: TestLibC by lazy { Native.load("c", TestLibC::class.java) }

    private fun assumeLinux() {
        // Request numbers and tested ioctls are Linux-specific.
        if (!System.getProperty("os.name").orEmpty().startsWith("Linux")) return
    }

    private fun pipe(): IntArray {
        val fds = IntArray(2)
        val rc = libc.pipe(fds)
        assertEquals(0, rc, "pipe() failed: errno=${Native.getLastError()}")
        return fds
    }

    private fun closeQuietly(vararg fds: Int) {
        for (fd in fds) if (fd >= 0) libc.close(fd)
    }

    private fun syscallNumber(name: String): Long {
        val arch = System.getProperty("os.arch").orEmpty().lowercase()
        return when (arch) {
            "amd64", "x86_64" -> when (name) {
                "getpid" -> 39
                "close" -> 3
                else -> error("unknown syscall: $name")
            }
            "aarch64", "arm64", "riscv64" -> when (name) {
                "getpid" -> 172
                "close" -> 57
                else -> error("unknown syscall: $name")
            }
            "x86", "i386", "i686", "arm", "armv7l", "armeabi-v7a" -> when (name) {
                "getpid" -> 20
                "close" -> 6
                else -> error("unknown syscall: $name")
            }
            else -> error("unsupported architecture: $arch")
        }
    }

    private val fionread = 0x541B

    @Test
    fun bufferIoctlCopiesIntoRequestedSlice() {
        assumeLinux()
        val fds = pipe()
        try {
            val payload = byteArrayOf(1, 2, 3, 4, 5)
            assertEquals(payload.size, libc.write(fds[1], payload, payload.size))

            val buffer = ByteArray(8)
            val rc = Kernel.ioctl(fds[0], fionread, buffer, offset = 2, length = 4)
            assertEquals(0, rc)
            assertEquals(0, Kernel.errno())

            val available = ByteBuffer.wrap(buffer, 2, 4)
                .order(ByteOrder.nativeOrder())
                .int
            assertEquals(payload.size, available)
            assertEquals(0, buffer[0].toInt())
            assertEquals(0, buffer[1].toInt())
            assertEquals(0, buffer[6].toInt())
            assertEquals(0, buffer[7].toInt())
        } finally {
            closeQuietly(fds[0], fds[1])
        }
    }

    @Test
    fun bufferIoctlDefaultRangeUsesWholeArray() {
        assumeLinux()
        val fds = pipe()
        try {
            val payload = byteArrayOf(9, 8, 7)
            assertEquals(payload.size, libc.write(fds[1], payload, payload.size))

            val buffer = ByteArray(4)
            assertEquals(0, Kernel.ioctl(fds[0], fionread, buffer))
            val available = ByteBuffer.wrap(buffer).order(ByteOrder.nativeOrder()).int
            assertEquals(payload.size, available)
        } finally {
            closeQuietly(fds[0], fds[1])
        }
    }

    @Test
    fun nativeMemoryAndPointerArePassedWithoutCopying() {
        assumeLinux()
        val fds = pipe()
        try {
            val payload = byteArrayOf(1, 2, 3, 4, 5)
            assertEquals(payload.size, libc.write(fds[1], payload, payload.size))

            NativeMemory(4).use { memory ->
                assertEquals(0, Kernel.ioctl(fds[0], fionread, memory))
                assertEquals(payload.size, memory.getInt(0))
                assertEquals(0, Kernel.errno())
            }

            NativeMemory(4).use { memory ->
                assertEquals(0, Kernel.ioctl(fds[0], fionread, memory.pointer))
                assertEquals(payload.size, memory.getInt(0))
            }

            NativeMemory(4).use { memory ->
                assertEquals(0, Kernel.ioctlOrThrow(fds[0], fionread, memory))
                assertEquals(payload.size, memory.getInt(0))
            }
        } finally {
            closeQuietly(fds[0], fds[1])
        }
    }

    @Test
    fun failureSetsErrnoAndSuccessResetsIt() {
        assumeLinux()
        val buffer = ByteArray(4)

        val sentinel = byteArrayOf(1, 2, 3, 4)
        assertEquals(-1, Kernel.ioctl(-1, fionread, sentinel))
        assertEquals(Errno.EBADF, Kernel.errno())
        assertEquals("Bad file descriptor", Kernel.strerror(Kernel.errno()))
        // A failed call must not write back into the user array.
        assertContentEquals(byteArrayOf(1, 2, 3, 4), sentinel)

        val fds = pipe()
        try {
            assertEquals(0, Kernel.ioctl(fds[0], fionread, buffer))
            assertEquals(0, Kernel.errno())
        } finally {
            closeQuietly(fds[0], fds[1])
        }
    }

    @Test
    fun ioctlOrThrowReportsErrno() {
        assumeLinux()
        val error = assertFailsWith<IoctlException> {
            Kernel.ioctlOrThrow(-1, fionread, ByteArray(4))
        }
        assertEquals(Errno.EBADF, error.errno)
        assertTrue(error.message!!.contains("Bad file descriptor"))
        assertTrue(error.message!!.contains("errno=9"))
    }

    @Test
    fun scalarAndNoArgumentOverloads() {
        assumeLinux()
        val fd = libc.open("/dev/ptmx", O_RDWR or O_NOCTTY)
        assertTrue(fd >= 0, "open(/dev/ptmx) failed: errno=${Native.getLastError()}")
        try {
            // TIOCEXCL: no argument.
            assertEquals(0, Kernel.ioctl(fd, TIOCEXCL))
            assertEquals(0, Kernel.errno())

            // TCXONC: int argument (TCION = 0).
            assertEquals(0, Kernel.ioctl(fd, TCXONC, TCION))
            assertEquals(0, Kernel.errno())

            // TCXONC: long argument (TCOOFF = 1), then resume output.
            assertEquals(0, Kernel.ioctl(fd, TCXONC, TCOOFF.toLong()))
            assertEquals(0, Kernel.ioctl(fd, TCXONC, TCION))

            // TIOCGWINSZ: buffer argument.
            val winsize = ByteArray(8)
            assertEquals(0, Kernel.ioctl(fd, TIOCGWINSZ, winsize))
            assertEquals(0, Kernel.errno())
        } finally {
            closeQuietly(fd)
        }
    }

    @Test
    fun scalarFailureSetsErrno() {
        assumeLinux()
        assertEquals(-1, Kernel.ioctl(-1, TCXONC, TCION))
        assertEquals(Errno.EBADF, Kernel.errno())

        val error = assertFailsWith<IoctlException> {
            Kernel.ioctlOrThrow(-1, TCXONC, TCOOFF.toLong())
        }
        assertEquals(Errno.EBADF, error.errno)
    }

    @Test
    fun syscallReportsErrnoAndResetsOnSuccess() {
        assumeLinux()
        // Invalid fd makes an allowed syscall fail without tripping seccomp.
        assertEquals(-1L, Kernel.syscall(syscallNumber("close"), -1L))
        assertEquals(Errno.EBADF, Kernel.errno())

        val pid = Kernel.syscall(syscallNumber("getpid"))
        assertTrue(pid > 0, "unexpected pid=$pid, errno=${Kernel.errno()}")
        assertEquals(0, Kernel.errno())
    }

    @Test
    fun syscallPassesArguments() {
        assumeLinux()
        val fds = pipe()
        try {
            val readFd = fds[0]
            assertEquals(0L, Kernel.syscall(syscallNumber("close"), readFd.toLong()))
            assertEquals(0, Kernel.errno())
            fds[0] = -1

            // The requested fd was closed.
            assertEquals(-1, Kernel.ioctl(readFd, fionread, ByteArray(4)))
            assertEquals(Errno.EBADF, Kernel.errno())
        } finally {
            closeQuietly(fds[0], fds[1])
        }
    }

    @Test
    fun syscallRejectsTooManyArguments() {
        assumeLinux()
        assertFailsWith<IllegalArgumentException> {
            Kernel.syscall(0, 1, 2, 3, 4, 5, 6, 7)
        }
    }

    @Test
    fun bufferBoundsAreCheckedBeforeSyscall() {
        assumeLinux()
        val buffer = ByteArray(4)
        assertFailsWith<IllegalArgumentException> { Kernel.ioctl(-1, fionread, buffer, -1, 1) }
        assertFailsWith<IllegalArgumentException> { Kernel.ioctl(-1, fionread, buffer, 0, -1) }
        assertFailsWith<IllegalArgumentException> { Kernel.ioctl(-1, fionread, buffer, 2, 3) }
        assertFailsWith<IllegalArgumentException> { Kernel.ioctl(-1, fionread, buffer, 5, 0) }

        // Empty trailing slice is valid and reaches the syscall.
        assertEquals(-1, Kernel.ioctl(-1, fionread, buffer, 4, 0))
        assertEquals(Errno.EBADF, Kernel.errno())
    }

    @Test
    fun highBitReadRequestOnRegularFile() {
        assumeLinux()
        val file = File.createTempFile("ioctl-flags", ".bin")
        try {
            val fd = libc.open(file.absolutePath, O_RDONLY)
            if (fd < 0) return
            try {
                val flags = ByteArray(8)
                // FS_IOC_GETFLAGS = _IOR('f', 1, long) -> high bit set.
                val rc = Kernel.ioctl(fd, FS_IOC_GETFLAGS, flags)
                if (rc == 0) {
                    assertEquals(0, Kernel.errno())
                    // Upper 4 bytes are not written by the kernel.
                    assertEquals(0, ByteBuffer.wrap(flags, 4, 4).int)
                } else {
                    assertTrue(
                        Kernel.errno() in setOf(Errno.ENOTTY, Errno.EOPNOTSUPP, Errno.ENOSYS, Errno.EINVAL),
                        "unexpected errno=${Kernel.errno()}",
                    )
                }
            } finally {
                closeQuietly(fd)
            }
        } finally {
            file.delete()
        }
    }

    private companion object {
        const val O_RDONLY = 0
        const val O_RDWR = 2
        const val O_NOCTTY = 0x100
        const val TIOCEXCL = 0x540C
        const val TCXONC = 0x540A
        const val TCION = 0
        const val TCOOFF = 1
        const val TIOCGWINSZ = 0x5413
        val FS_IOC_GETFLAGS = 0x80086601.toInt()
    }
}
