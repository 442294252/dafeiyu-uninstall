# 大肥鱼卸载

一款 Android 上的应用管理工具，有 **Root 版**和 **ADB 版（Shizuku 授权）**。**主要功能是保留数据卸载**：卸载应用时保留它的数据，适合用来测试软件；之后重装同签名、同包名的应用，还能接着用原来的数据。

不用 Root 也可以保留数据卸载，ADB 版通过 Shizuku 授权取得 ADB 权限。软件没有备份数据的功能，已经有很成熟的软件了，酷安很多，所以就没加。

<p align="center">
  <img src="docs/screenshots/01-home-themes.png" width="31%" alt="主界面：用户空间、应用商店入口与主题配色">
  <img src="docs/screenshots/02-app-actions.png" width="31%" alt="应用操作面板：保留数据卸载、不保留数据卸载、冻结应用等">
  <img src="docs/screenshots/03-recover-system-apps.png" width="31%" alt="已卸载并保留数据的系统应用列表，每项都有找回按钮">
</p>

<p align="center"><sub>主界面与主题 · 应用操作面板 · 找回已卸载的系统应用</sub></p>

## 功能

- **保留数据卸载**：主要功能。适合测试软件时使用，卸载后数据还在，重装同签名、同包名的应用即可继续使用。
- **系统软件管理**：可以卸载和冻结系统软件，也能重新启用被冻结的应用。
- **找回系统应用**：被卸载的系统预装应用可以直接找回，重新安装并启用。
- **应用商店跳转**：按手机系统自动跳到对应的应用商店，例如 HyperOS 跳到小米应用商店；Play 商店也保留单独入口。
- 还支持普通卸载（连同数据一起删除）、双开空间（用户 999）、搜索和只看已卸载但保留数据的条目。
- 提供 13 套主题；点开应用还能快捷进入系统应用管理、MT 管理器和该应用的商店页面。每次操作都会显示实际命令、退出码和原始输出。

## ADB 版（Shizuku）

两个版本的软件名都叫「大肥鱼卸载」，靠包名区分：Root 版是 `com.deiyu.ahri`，ADB 版是 `com.deiyu.ahri.adb`，可以同时安装。ADB 版不需要 Root，列表读取和所有管理操作都通过 **Shizuku** 的 ADB shell 权限执行。

先在手机上安装并启动 Shizuku（用无线调试或电脑 ADB 启动），保持 Shizuku 在后台运行，再打开本应用。应用会请求 Shizuku 授权，在弹窗里点「允许」即可使用。未安装 Shizuku 或未授权时，管理功能不可用。

## 使用变化

- Root 版打开时不再自动检测 Root，点击标题「大肥鱼卸载」旁的 **ROOT** 按钮才会检测；检测通过后才会读取应用列表和执行操作。
- 两个版本的搜索框都固定在顶部悬浮，背景 85% 不透明，往下滑动应用列表时也一直可见。

## 兼容性

此前只在 HyperOS 上测试通过的是 Root 版 1.5，其他品牌暂未测试。**1.6 的改动（手动 ROOT 检测、悬浮搜索框）和 ADB 版还没在真机上实测**，其他品牌也未测试，不保证可以正常使用。

支持 Android 7.0+（minSdk 24）。Root 版需要 Root 权限（Magisk、KernelSU、APatch 等）；ADB 版需要 Shizuku。即使有 Root 或 Shizuku，个别受保护的系统应用仍可能被系统拒绝卸载或冻结。

使用前请先备份重要数据。保留数据卸载底层执行 `pm uninstall -k --user <用户> '<包名>'`，`-k` 只能保证保留数据目录，缓存和 ART profile 仍可能被系统清理。

## 关于这个项目

这是用**大肥鱼**写的。我不是程序员，不会写代码，代码、脚本和文档主要都是在它的帮助下一点点完成的。肯定有不够好的地方，请多包涵，也欢迎指正。

## 主题与致谢

软件的主题部分参考并取材于这两个开源项目：

- [EasyBangumi](https://github.com/easybangumiorg/EasyBangumi)
- [Monica](https://github.com/Monica-Pass/Monica)

很感谢两个项目的作者愿意分享。没有事先征求同意就借用了主题设计，**非常抱歉**；如果给项目或作者带来困扰，请联系我调整或删除。

## 下载与安装

安装包放在 [Releases](https://github.com/442294252/dafeiyu-uninstall/releases) 里，当前都是 **1.6**（versionCode 18）：Root 版文件是 `dafeiyu-1.6.apk`，ADB 版文件是 `dafeiyu-adb-1.6.apk`。两个版本是独立的安装包；后续升级需要沿用各自的签名私钥，否则无法覆盖安装旧版本。Root 版 1.6 用了新的签名私钥，升级前需要先卸载旧版 Root 1.5。

## 从源码构建

需要 JDK 21、`aapt`、`zipalign`、`apksigner`，以及 `tools/android.jar`、`tools/r8.jar` 和 `tools/shizuku/` 下的 Shizuku 13.1.5 依赖（不随仓库提供）。Root 版签名凭据从环境变量读取：

```bash
KEYSTORE_PASS='你的库口令' bash build.sh
```

可选变量：`KEYSTORE`（默认 `keepuninstall.keystore`）、`KEY_ALIAS`（默认 `deiyu`）、`KEY_PASS`（默认与库口令相同）。Windows 上也可以用 PowerShell 构建两个版本：

```powershell
$env:KEYSTORE_PASS = '你的库口令'
$env:KEY_PASS = $env:KEYSTORE_PASS
powershell -ExecutionPolicy Bypass -File .\build-root.ps1 -Keystore .\tools\keepuninstall-root.keystore -OutDir .\dist
powershell -ExecutionPolicy Bypass -File .\build-adb.ps1 -Keystore .\tools\keepuninstall-adb.keystore -OutDir .\dist
```

签名私钥、`build/`、`dist/`、`tools/` 和 APK 均已被 `.gitignore` 排除，不会提交到仓库。
