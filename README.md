# FlashScope · 闪存体检

## 1.4 beta · Check a result / 如何核对结果

Use **System read**, **Run live** or **Import report**. Tap **Explain** beside the result to check its source. **More** contains Help, Language, Check code and report tools. **Check code** starts a fresh scan with six digits chosen by the buyer. The code is a visual check, not proof of authenticity.

| Source / 来源 | What it means / 含义 |
| --- | --- |
| On device / 本机直读 | The app read locally accessible fields. 未读到无法判断磨损。 |
| Live script / 脚本回传 | The running app received one reply. A modified script can lie. 脚本数据未经认证。 |
| Imported TXT / 外部 TXT | Unverified. Any text can be edited. 文本可修改，不能转签。 |
| History / 历史报告 | Signature validated against the current installation. 仅证明签名后内容未改，保留原始来源。 |

**Run live** (Android 10+) exports a unique pair of scripts. Use your trusted handheld root runner to run the named file in Download within three minutes. Return to FlashScope. No intermediate report, network access or root permission for the app is needed. Requires Android shell tools including base64 and am, a sender allowed to deliver DUMP-protected broadcasts and a running app process. The app tries to remove both scripts after use or cancellation. If the process is killed, delete the unused pair and start over.

点彩色状态栏旁的「说明」查看来源和可信范围。「更多」包含语言、验机码和报告工具。点「实时运行」，可填写买家指定的六位验机码。在 3 分钟内用可信的掌机 Root 工具执行弹窗指定的 run_ 文件，返回应用查看。应用退出或工具不兼容时请重新开始或改用 TXT。每次只接受一个匹配会话的结果，无法鉴别已被修改的脚本。请只运行刚导出的脚本。

**Save signed** creates a minimal .fsr with origin, model, storage type, time, code and three readings. Import to verify it locally. The Android Keystore key stays with this installation. Clearing app data or uninstalling can invalidate verification. No remote verification or device attestation. A copied text summary has no signature.

「保存签名报告」仅保存来源、机型、存储类型、时间、验机码及三项读数。用「导入报告」在同一次安装中验证 .fsr。重装、清除数据或换机后无法验签。签名不验证硬件真实性，复制的文本没有签名。

**Run live** recalls the most recent signed script result with at least one usable reading. **Run again** starts a new session. A matching session links a response to a request but cannot prove the script is genuine.

「实时运行」保留最近一次有有效读数的回传，仅在应用内保存一条签名摘要。再次进入会显示原检测时间，点「重新运行」复测。取消、超时和导入文件都不会更新这条记录。

Match the full filename shown in FlashScope. The date and local time follow run_ (YYYYMMDD_HHMMSS). Back and outside taps keep the timer running. Choose Cancel and confirm to stop.

请核对弹窗中的完整文件名，run_ 后依次是生成日期和本地时间（年月日_时分秒）。按返回键或点弹窗外仍会继续等待。点「取消」并确认后，本次脚本失效。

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
