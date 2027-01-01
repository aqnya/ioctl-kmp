package dev.linux

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class IoctlRequestTest {
    @Test
    fun encodesAsmGenericLayout() {
        // FS_IOC_GETFLAGS = _IOR('f', 1, long)
        assertEquals(0x80086601.toInt(), IoctlRequest.ior('f'.code, 1, 8))
        // FS_IOC_SETFLAGS = _IOW('f', 2, long)
        assertEquals(0x40086602.toInt(), IoctlRequest.iow('f'.code, 2, 8))
        // _IOWR('b', 1, 32-byte struct) = BINDER_WRITE_READ on 64-bit
        assertEquals(0xC0206201.toInt(), IoctlRequest.iowr('b'.code, 1, 32))
        // _IO('T', 0x54)
        assertEquals(0x00005454, IoctlRequest.io('T'.code, 0x54))
    }

    @Test
    fun decodesEveryField() {
        val request = IoctlRequest.iowr(0xAB, 0x42, 0x1234)
        assertEquals(IoctlRequest.DIR_READ_WRITE, IoctlRequest.dir(request))
        assertEquals(0xAB, IoctlRequest.type(request))
        assertEquals(0x42, IoctlRequest.nr(request))
        assertEquals(0x1234, IoctlRequest.size(request))
    }

    @Test
    fun roundTripsFieldExtremes() {
        val request = IoctlRequest.encode(3, 0xFF, 0xFF, 0x3FFF)
        assertEquals(-1, request)
        assertEquals(3, IoctlRequest.dir(request))
        assertEquals(0xFF, IoctlRequest.type(request))
        assertEquals(0xFF, IoctlRequest.nr(request))
        assertEquals(0x3FFF, IoctlRequest.size(request))
    }

    @Test
    fun rejectsOutOfRangeFields() {
        assertFailsWith<IllegalArgumentException> { IoctlRequest.encode(-1, 0, 0, 0) }
        assertFailsWith<IllegalArgumentException> { IoctlRequest.encode(4, 0, 0, 0) }
        assertFailsWith<IllegalArgumentException> { IoctlRequest.encode(0, 0x100, 0, 0) }
        assertFailsWith<IllegalArgumentException> { IoctlRequest.encode(0, 0, -1, 0) }
        assertFailsWith<IllegalArgumentException> { IoctlRequest.encode(0, 0, 0x100, 0) }
        assertFailsWith<IllegalArgumentException> { IoctlRequest.encode(0, 0, 0, 0x4000) }
        assertFailsWith<IllegalArgumentException> { IoctlRequest.encode(0, 0, 0, -1) }
    }

    @Test
    fun errnoMessagesMatchLinuxText() {
        assertEquals("Bad file descriptor", Errno.message(Errno.EBADF))
        assertEquals("Inappropriate ioctl for device", Errno.message(Errno.ENOTTY))
        assertEquals("Operation not permitted", Errno.message(Errno.EPERM))
        assertTrue(Errno.message(9999).contains("Unknown"))
    }
}
