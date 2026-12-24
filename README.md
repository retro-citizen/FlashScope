# FlashScope · 闪存体检

[下载 Beta 5 APK / Download Beta 5 APK](https://github.com/retro-citizen/FlashScope/releases/download/v1.4-beta5/FlashScope-v1.4-beta5.apk) · [核查源码 / Review source](https://github.com/retro-citizen/FlashScope/tree/v1.4-beta5)

**防君子不防小人。** Beta 帮你识别改过的报告，无法排除蓄意造假。现场验机先用「系统直读」。读不到时，用掌机自带的 Root 工具「实时运行」，三分钟内核对本次回传。上次结果会标明时间，可点「重新运行」复测。

TXT 可以编辑。本机验签只能确认报告签名后没被改过。读取和解析代码完全公开，欢迎核查。结果取决于设备上报的数据。「未读到」表示无法判断磨损。

**It keeps honest people honest. It can’t stop a determined fraudster.** Try **System read** first. If readings are missing, choose **Run live** and use the handheld’s root tool within three minutes. The app matches the reply to that session. **Run again** refreshes a dated result.

TXT files are editable. A valid local signature only confirms the report hasn’t changed since signing. The reader and parser are open source. Results depend on what the device reports. Missing readings tell you nothing about wear.

## Language / 语言

FlashScope follows your system language by default. Chinese locales use Simplified Chinese. All other locales use English. Open **More**, then tap **Language** or **语言 / EN** to choose **System default**, **简体中文**, or **English**. The app remembers your choice and keeps the current report open when you switch.

默认跟随系统。中文系统使用简体中文，其他系统使用英文。点「更多」中的「语言 / EN」或「Language」即可切换，应用会记住选择。

## Quick start

Install the APK from [Releases](https://github.com/retro-citizen/FlashScope/releases/latest). The app reads storage health locally without root or USB debugging. Lifetime A and B are separate wear estimates in 10% intervals. Do not add them together. Missing readings do not indicate good health.

If your handheld has a trusted root script runner, back up existing reports, export both scripts to Download, run only the freshly exported `run_flash_probe.sh` and use **Import report** to open `flash_probe_report.txt`. The script overwrites any previous report with the same name.

在 Android 掌机上离线查看 UFS 和 eMMC 的寿命估算及备用块状态。应用无需联网、Root 或 USB 调试，不做写入压测。

[下载最新版 APK](https://github.com/retro-citizen/FlashScope/releases/latest) · Android 8.0 及以上

## 使用

打开应用即可检测。部分固件限制普通应用读取健康信息，缺失的指标会显示为「未读到」。如果已有 flash_probe v4 报告，直接点「导入报告」。

### 可选的 Root 脚本方案

仅适用于提供可信 Root 脚本执行功能的掌机。应用本身不申请 Root。

1. 先备份 Download 中的旧报告并移走同名旧脚本。在「更多 → TXT 脚本」中点「导出两个脚本」。Android 8 和 9 需要手动选择两次保存位置。
2. 确认内置存储 Download 中有刚导出的 `flash_probe.sh` 和 `run_flash_probe.sh`，且文件名没有额外编号。只运行可信且未被改动的脚本。
3. 用掌机自带的 Root 脚本功能执行 `run_flash_probe.sh`。它会调用主脚本，覆盖 Download 中的 `flash_probe_report.txt`。
4. 回到应用点「导入报告」，在内置存储的 Download 中选择该文件。核对机型和生成时间，点「系统直读」可恢复实时检测。

应用读取完整的 v4 文本报告（上限 512 KB），按健康字段完整度选择单个控制器。报告可能包含设备型号、固件、内存和系统路径，请在分享前检查内容。

## 读数

寿命 A、B 分别按 10% 一档显示已消耗的额定寿命。例如 0x01 表示已消耗 0–10%。备用块指标单独显示。读数无法证明芯片是否全新，也不能预测故障时间。

## 构建

在 PowerShell 中运行 `./build.ps1 -Tools <工具目录>`。工具目录需包含 JDK 17（jdk17*）、Android SDK Platform 34（android-34）和 Build Tools 34（android-14）。脚本生成本地测试签名，不能覆盖安装正式版。

仓库不包含实机报告。解析器测试需要自行准备对应的七份 v4 样例。

Run standalone receipt tests with JDK 17 from the source directory.

    javac -encoding UTF-8 -d build/test Receipt.java tests/ReceiptCheck.java
    java -cp build/test local.flashscope.ReceiptCheck
