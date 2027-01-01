# ioctl-kmp

Kotlin Multiplatform library for calling Linux `ioctl(2)` and `syscall(2)` directly from Kotlin.

## Features

- `commonMain`: `Kernel` API (including `syscall`), `IoctlRequest` (`_IO` / `_IOR` / `_IOW` / `_IOWR` encoding and decoding), `Errno`, `IoctlException`, `NativeMemory` / `NativePointer`
- `jvmMain`: calls libc `ioctl` / `syscall` through JNA 5.19.1
- `androidMain`: calls libc through a bundled JNI shim (`libioctl_kmp.so`) — no JNA dependency; supports `armeabi-v7a` / `arm64-v8a` / `x86` / `x86_64`
- The JVM target is Linux; request encoding uses the Linux asm-generic layout (x86, x86_64, arm, arm64, riscv)
- Licensed under Apache-2.0

## Installation

```kotlin
// settings.gradle.kts / settings.gradle
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    // Multi-module KMP coordinate: com.github.<user>.<repo>:<module>:<tag>
    implementation("com.github.aqnya.ioctl-kmp:ioctl:v2.0.0")
}
```

## Usage

`ioctl` returns the raw native result: `0` (or a positive value returned by the
driver) on success, `-1` on failure. After a failure, `Kernel.errno()` returns
the error code of the calling thread; after a success it is reset to `0`.

```kotlin
import dev.linux.Errno
import dev.linux.Kernel
import dev.linux.IoctlException
import dev.linux.IoctlRequest
import dev.linux.NativeMemory
import dev.linux.NativePointer

// 1. Commands that take no argument
val rc1 = Kernel.ioctl(fd, 0x540C) // e.g. TIOCEXCL

// 2. Argument passed by value (not a pointer):
//    Int is zero-extended to 32 bits, Long is passed as a native word
val rc2 = Kernel.ioctl(fd, 0x540A, 0)          // e.g. TCXONC(TCION)
val rc3 = Kernel.ioctl(fd, 0x540A, 1L)         // e.g. TCXONC(TCOOFF)

// 3. Pointer to a struct/buffer: the typical _IOR / _IOW / _IOWR case
val flags = ByteArray(8)
val getFlags = IoctlRequest.ior('f'.code, 1, 8) // FS_IOC_GETFLAGS
val rc4 = Kernel.ioctl(fd, getFlags, flags)
if (rc4 == -1) {
    val errno = Kernel.errno()
    println("ioctl failed: ${Kernel.strerror(errno)} ($errno)")
}

// 4. Throwing variant
try {
    Kernel.ioctlOrThrow(fd, getFlags, flags)
} catch (e: IoctlException) {
    println("errno=${e.errno}: ${e.message}")
}

// 5. Using only a slice of an array as the buffer (written back only on success)
val buffer = ByteArray(64)
Kernel.ioctl(fd, getFlags, buffer, offset = 8, length = 8)

// 6. Custom command numbers
val CMD = IoctlRequest.iowr('x'.code, 3, 16) // _IOWR('x', 3, 16)
val payload = ByteArray(16)
Kernel.ioctlOrThrow(fd, CMD, payload)

// 7. Calling a Linux syscall directly (up to 6 args, passed as native words)
val pid = Kernel.syscall(172L) // aarch64 SYS_getpid; 39 on x86_64
if (pid == -1L) {
    println("syscall failed: ${Kernel.strerror(Kernel.errno())}")
}

// 8. Bundled native-memory wrappers: no JNA Memory / Pointer types needed
val data = NativeMemory(1024)
try {
    data.clear()
    val command = NativeMemory(16)
    try {
        command.setPointer(0, data.pointer) // struct field pointing to data
        command.setInt(8, 1024)              // length
        command.setInt(12, 0)               // flags
        Kernel.ioctlOrThrow(fd, CMD, command)
    } finally {
        command.close()
    }
    val bytes = data.readBytes(0, 64)       // read data back from native memory
} finally {
    data.close()
}
```

### Native memory and pointers

`NativeMemory` and `NativePointer` live in `commonMain` and replace direct
references to JNA's `Memory` / `Pointer` data types in consumer code:

- `NativeMemory(size)` allocates native memory; `close()` releases it (safe to
  call repeatedly). It supports `clear()`, `read` / `write`, `readBytes` /
  `writeBytes`, and native-byte-order accessors for `Byte` / `Short` / `Int` /
  `Long` / `Float` / `Double` / `NativePointer`.
- `NativeMemory.address` / `.pointer` writes the address into struct fields
  (e.g. pointer-plus-length command structures) or passes it directly to the
  kernel via `Kernel.ioctl(fd, request, pointer)` without copying through a
  `ByteArray`.
- `NativePointer(address)` is a cross-platform value type;
  `NativePointer.NULL` represents the null pointer.

### Obtaining an fd

The library only accepts already-open file descriptors and does not open or
close files itself:

- Android: `android.system.Os.open(path, flags, mode)` returns an fd directly.
- JVM: a `FileDescriptor` from `FileInputStream` / `RandomAccessFile`, or a
  libc `open` call through JNA.

### Caveats

- `ioctl(fd, request, arg: Int/Long)` passes **arg by value** as the third
  argument. If the driver expects a pointer (`_IOR` / `_IOW` / `_IOWR`), use the
  `ByteArray` overload instead.
- `ByteArray` overload: `arg[offset until offset + length]` is copied into
  native memory before the call and written back on success (return value
  `>= 0`); on failure the array is left untouched.
- `Kernel.syscall(number, vararg args: Long)` calls libc `syscall` directly:
  arguments are passed as native words, at most six; on failure it returns
  `-1` and sets `Kernel.errno()`. Only integer by-value arguments are supported.
- `Kernel.errno()` is thread-local: it reflects only the most recent
  `ioctl` / `syscall` call on the calling thread.
- Request encodings differ on non-Linux platforms; only Linux has been
  validated for the JVM target.
- Android consumers need neither the NDK nor JNA: the AAR bundles
  `libioctl_kmp.so` for all supported ABIs.

## License

Apache-2.0 — see [LICENSE](LICENSE).
