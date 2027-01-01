package dev.linux

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NativeMemoryTest {
    @Test
    fun exposesAddressAndPointerAndClears() {
        NativeMemory(8).use { memory ->
            assertEquals(8, memory.size)
            assertTrue(memory.address != 0L)
            assertEquals(NativePointer(memory.address), memory.pointer)
            assertFalse(memory.pointer.isNull)

            memory.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
            memory.clear()
            assertContentEquals(ByteArray(8), memory.readBytes())
        }
    }

    @Test
    fun readsAndWritesSlicesAndPrimitives() {
        NativeMemory(16).use { memory ->
            val source = byteArrayOf(9, 8, 7, 6)
            memory.write(offset = 4, source = source, sourceOffset = 1, length = 2)
            val destination = ByteArray(6)
            memory.read(offset = 4, destination = destination, destinationOffset = 2, length = 2)
            assertContentEquals(byteArrayOf(0, 0, 8, 7, 0, 0), destination)
            assertContentEquals(byteArrayOf(8, 7), memory.readBytes(offset = 4, length = 2))

            memory.setInt(0, 0x01020304)
            assertEquals(0x01020304, memory.getInt(0))
            memory.setLong(8, 0x0102030405060708L)
            assertEquals(0x0102030405060708L, memory.getLong(8))
            memory.setDouble(0, 1.5)
            assertEquals(1.5, memory.getDouble(0))
        }
    }

    @Test
    fun readsAndWritesPointers() {
        NativeMemory(8).use { memory ->
            val target = NativePointer(0x123456789AL)
            memory.setPointer(0, target)
            assertEquals(target, memory.getPointer(0))
            memory.setPointer(0, NativePointer.NULL)
            assertEquals(NativePointer.NULL, memory.getPointer(0))
        }
    }

    @Test
    fun validatesBoundsAndClosedState() {
        assertFailsWith<IllegalArgumentException> { NativeMemory(-1) }

        val memory = NativeMemory(4)
        assertFailsWith<IllegalArgumentException> { memory.readBytes(-1, 1) }
        assertFailsWith<IllegalArgumentException> { memory.readBytes(4, 1) }
        assertFailsWith<IllegalArgumentException> { memory.read(-1, ByteArray(1)) }
        assertFailsWith<IllegalArgumentException> { memory.read(3, ByteArray(2)) }
        assertFailsWith<IllegalArgumentException> { memory.write(0, ByteArray(5)) }
        assertFailsWith<IllegalArgumentException> {
            memory.write(0, ByteArray(1), sourceOffset = 1, length = 1)
        }

        memory.close()
        // Closing twice is a no-op.
        memory.close()
        assertFailsWith<IllegalStateException> { memory.getInt(0) }
    }
}
