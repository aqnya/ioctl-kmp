package dev.ioctl

/**
 * Builds and decodes Linux `_IOC` ioctl request numbers using the
 * asm-generic layout (x86, x86_64, arm, arm64, riscv).
 *
 * ```
 * 31   30   29 .. 16   15 .. 8   7 .. 0
 * dir (2)  size (14)  type (8)  nr (8)
 * ```
 *
 * Mirrors the C macros `_IO`, `_IOR`, `_IOW`, `_IOWR`, `_IOC_DIR`, `_IOC_TYPE`,
 * `_IOC_NR` and `_IOC_SIZE`.
 */
object IoctlRequest {
    const val DIR_NONE = 0
    const val DIR_WRITE = 1
    const val DIR_READ = 2
    const val DIR_READ_WRITE = DIR_READ or DIR_WRITE

    private const val NR_MASK = 0xFF
    private const val TYPE_MASK = 0xFF
    private const val SIZE_MASK = 0x3FFF
    private const val DIR_MASK = 0x3

    /** `_IO(type, nr)` — no argument. */
    fun io(type: Int, nr: Int): Int = encode(DIR_NONE, type, nr, 0)

    /** `_IOR(type, nr, size)` — kernel reads from a user buffer. */
    fun ior(type: Int, nr: Int, size: Int): Int = encode(DIR_READ, type, nr, size)

    /** `_IOW(type, nr, size)` — kernel writes to a user buffer. */
    fun iow(type: Int, nr: Int, size: Int): Int = encode(DIR_WRITE, type, nr, size)

    /** `_IOWR(type, nr, size)` — kernel reads and writes a user buffer. */
    fun iowr(type: Int, nr: Int, size: Int): Int = encode(DIR_READ_WRITE, type, nr, size)

    /** `_IOC(dir, type, nr, size)`. All fields must fit their bit widths. */
    fun encode(dir: Int, type: Int, nr: Int, size: Int): Int {
        require(dir in 0..DIR_MASK) { "dir must be in 0..$DIR_MASK: $dir" }
        require(type in 0..TYPE_MASK) { "type must be in 0..$TYPE_MASK: $type" }
        require(nr in 0..NR_MASK) { "nr must be in 0..$NR_MASK: $nr" }
        require(size in 0..SIZE_MASK) { "size must be in 0..$SIZE_MASK: $size" }
        return (dir shl 30) or
            (type shl 8) or
            nr or
            (size shl 16)
    }

    /** `_IOC_DIR(request)`. */
    fun dir(request: Int): Int = (request ushr 30) and DIR_MASK

    /** `_IOC_TYPE(request)`. */
    fun type(request: Int): Int = (request ushr 8) and TYPE_MASK

    /** `_IOC_NR(request)`. */
    fun nr(request: Int): Int = request and NR_MASK

    /** `_IOC_SIZE(request)`. */
    fun size(request: Int): Int = (request ushr 16) and SIZE_MASK
}
