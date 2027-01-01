# ioctl-kmp

Kotlin Multiplatform 库：在 Kotlin 中直接调用 Linux `ioctl(2)` 与 `syscall(2)`。

- `commonMain`：`Ioctl` API（含 `syscall`）、`IoctlRequest`（`_IO` / `_IOR` / `_IOW` / `_IOWR` 编码与解码）、`Errno`、`IoctlException`、`NativeMemory` / `NativePointer`
- `jvmMain`：基于 JNA 5.19.1 调用 libc `ioctl` / `syscall`
- `androidMain`：基于内置 JNI shim（`libioctl_kmp.so`）调用 libc，不依赖 JNA；支持 armeabi-v7a / arm64-v8a / x86 / x86_64
- JVM 面向 Linux；请求编码使用 Linux asm-generic 布局（x86、x86_64、arm、arm64、riscv）
- 许可证：Apache-2.0

## 使用（JitPack）

```kotlin
// settings.gradle.kts / settings.gradle
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    // 多模块 KMP 工程使用 com.github.<user>.<repo>:<module>:<tag>
    implementation("com.github.aqnya.ioctl-kmp:ioctl:v1.0.4")
}
```

`ioctl` 返回原生结果：成功为 `0`（或驱动返回的正值），失败为 `-1`；失败后
`Ioctl.errno()` 返回当前线程的 errno，成功后重置为 `0`。

```kotlin
import dev.ioctl.Errno
import dev.ioctl.Ioctl
import dev.ioctl.IoctlException
import dev.ioctl.IoctlRequest
import dev.ioctl.NativeMemory
import dev.ioctl.NativePointer

// 1. 无参数命令
val rc1 = Ioctl.ioctl(fd, 0x540C) // e.g. TIOCEXCL

// 2. 按值传参（不是指针）：Int 零扩展为 32 位，Long 按 native word 传递
val rc2 = Ioctl.ioctl(fd, 0x540A, 0)          // e.g. TCXONC(TCION)
val rc3 = Ioctl.ioctl(fd, 0x540A, 1L)         // e.g. TCXONC(TCOOFF)

// 3. 传结构体/缓冲区指针：典型的 _IOR / _IOW / _IOWR 用法
val flags = ByteArray(8)
val getFlags = IoctlRequest.ior('f'.code, 1, 8) // FS_IOC_GETFLAGS
val rc4 = Ioctl.ioctl(fd, getFlags, flags)
if (rc4 == -1) {
    val errno = Ioctl.errno()
    println("ioctl 失败: ${Ioctl.strerror(errno)} ($errno)")
}

// 4. 直接抛异常
try {
    Ioctl.ioctlOrThrow(fd, getFlags, flags)
} catch (e: IoctlException) {
    println("errno=${e.errno}: ${e.message}")
}

// 5. 只使用数组的一段作为缓冲区（调用成功才回写）
val buffer = ByteArray(64)
Ioctl.ioctl(fd, getFlags, buffer, offset = 8, length = 8)

// 6. 自定义命令号
val CMD = IoctlRequest.iowr('x'.code, 3, 16) // _IOWR('x', 3, 16)
val payload = ByteArray(16)
Ioctl.ioctlOrThrow(fd, CMD, payload)

// 7. 直接调用 Linux syscall（最多 6 个参数，按 native word 传递）
val pid = Ioctl.syscall(172L) // aarch64 SYS_getpid；x86_64 为 39
if (pid == -1L) {
    println("syscall 失败: ${Ioctl.strerror(Ioctl.errno())}")
}

// 8. 使用内置原生内存包装，不需要引用 JNA 的 Memory / Pointer 类型
val data = NativeMemory(1024)
try {
    data.clear()
    val command = NativeMemory(16)
    try {
        command.setPointer(0, data.pointer) // 结构体内嵌指向 data 的指针
        command.setInt(8, 1024)             // 长度
        command.setInt(12, 0)               // flags
        Ioctl.ioctlOrThrow(fd, CMD, command)
    } finally {
        command.close()
    }
    val bytes = data.readBytes(0, 64)       // 从原生内存读回数据
} finally {
    data.close()
}
```

### 原生内存与指针包装

`NativeMemory` 与 `NativePointer` 位于 `commonMain`，用于替代消费方对 JNA
`Memory` / `Pointer` 等数据类型的直接引用：

- `NativeMemory(size)` 分配原生内存，`close()` 释放（可重复调用）；支持
  `clear()`、`read` / `write`、`readBytes` / `writeBytes`，以及按 native 字节序访问
  `Byte` / `Short` / `Int` / `Long` / `Float` / `Double` / `NativePointer`。
- `NativeMemory.address` / `.pointer` 用于把地址写入结构体字段（例如指针 + 长度的
  命令结构），或作为 `Ioctl.ioctl(fd, request, pointer)` 的参数直接传给内核，不走
  `ByteArray` 拷贝。
- `NativePointer(address)` 是跨平台的值类型；`NativePointer.NULL` 表示空指针。

### 如何拿到 fd

库只接受已打开的 fd，不负责 `open`/`close`：

- Android：`android.system.Os.open(path, flags, mode)` 直接返回 fd；
- JVM：通过 `FileInputStream` / `RandomAccessFile` 的 `FileDescriptor`，或 JNA 调用 libc `open`。

### 注意事项

- `ioctl(fd, request, arg: Int/Long)` 把参数**按值**传入第三参数；若驱动期望指针（`_IOR`/`_IOW`/`_IOWR`），必须用 `ByteArray` 重载。
- `ByteArray` 重载：调用前把 `arg[offset until offset + length]` 拷入本地内存，成功（返回值 `>= 0`）后回写；失败时不改动数组。
- `Ioctl.syscall(number, vararg args: Long)` 直接调用 libc `syscall`：参数按 native word 传递，最多 6 个；失败返回 `-1` 并设置 `Ioctl.errno()`。仅支持按值传递的整数参数。
- `Ioctl.errno()` 是线程局部的，只反映本线程最近一次 `ioctl`/`syscall` 调用。
- 非 Linux 平台请求编码布局不同；JVM 端仅验证了 Linux。
- Android 上不需要 NDK：JNA AAR 自带各 ABI 的 `libjnidispatch.so`，随 APK 打包即可。

## 构建与测试

```bash
./gradlew :ioctl:jvmTest          # common + JVM 测试
./gradlew :ioctl:assemble         # 编译 JVM 与 Android AAR
```

在 Termux/Android 主机上运行 JVM 测试时，glibc 版 JNA 分发库不可用，需要指向
bionic 版（JNA AAR 中的 `jni/<abi>/libjnidispatch.so`）：

```bash
mkdir -p jna-bionic
AAR=$(find ~/.gradle/caches/modules-2/files-2.1/net.java.dev.jna/jna/5.19.1 -name 'jna-5.19.1.aar' | head -1)
unzip -oq -j "$AAR" jni/arm64-v8a/libjnidispatch.so -d jna-bionic
./gradlew :ioctl:jvmTest -PjnaBootLibraryPath="$PWD/jna-bionic"
```

## 发布（JitPack）

仓库已配置 `jitpack.yml`（OpenJDK 17 + 只执行 `:ioctl:publishToMavenLocal`，跳过测试）：

1. 提交并推送代码：
   ```bash
   git add -A && git commit -m "chore: prepare jitpack release"
   git push origin main
   ```
2. 打 tag 并推送（tag 即依赖版本号）：
   ```bash
   git tag v1.0.4
   git push origin v1.0.4
   ```
   推送 `v*` tag 会自动触发 GitHub Actions 工作流
   `.github/workflows/publish.yml`：它请求 JitPack 构建该 tag 并轮询构建状态，
   失败时输出日志。也可以在 Actions 页面通过 `workflow_dispatch` 手动指定已有 tag。
3. 查看构建日志：
   - `https://jitpack.io/#aqnya/ioctl-kmp/v1.0.4`
   - `https://jitpack.io/com/github/aqnya/ioctl-kmp/v1.0.4/build.log`
4. 构建成功后的依赖坐标：
   ```kotlin
   implementation("com.github.aqnya.ioctl-kmp:ioctl:v1.0.4")
   ```

说明：

- JitPack 多模块坐标格式为 `com.github.<user>.<repo>:<module>:<tag>`；KMP 元数据中的平台模块（`ioctl-jvm`、`ioctl-android`）会按同一 group 发布，Gradle 可直接解析 `ioctl`。
- 需要重新构建同一个 tag 时，可在 JitPack 页面点击 Rebuild；公开仓库构件 7 天后不可变。
- 版本由 `-Pversion` 或 `VERSION` 环境变量提供，本地未指定时默认为 `1.0.4`。

## Android 原生库说明

`ioctl-android` AAR 内置自行编译的 `libioctl_kmp.so`（arm64-v8a / armeabi-v7a / x86 /
x86_64），通过 JNI 直接调用 libc `ioctl` / `syscall` 以及原生内存分配函数，因此
Android 端不依赖 JNA。消费方仍然只需要：

```kotlin
implementation("com.github.aqnya.ioctl-kmp:ioctl:v1.0.4")
```

`ioctl-jvm` 仍使用 JNA 5.19.1。JNI 源码位于
`ioctl/src/androidMain/cpp/ioctl_jni.c`，由 GitHub Actions 工作流
`.github/workflows/build-native.yml` 在 Ubuntu 上使用官方 Android NDK 构建
所有 ABI，并自动提交更新后的 `jniLibs`。本地重新编译需安装 Android NDK 并设置
`ANDROID_NDK_HOME`：

```bash
./ioctl/src/androidMain/cpp/build-android-jni.sh
```

旧版本（v1.0.3 及更早）的 `ioctl-android` 曾通过 JNA AAR 的 `libjnidispatch.so`
实现；现在改为内置 JNI 后不再需要 JNA 的原生库或依赖。
