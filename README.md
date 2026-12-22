# 大肥鱼卸载

一款 Android 上的 Root 应用管理工具，**主要功能是保留数据卸载**。卸载应用时保留它的数据，适合用来测试软件；之后重装同签名、同包名的应用，还能接着用原来的数据。
不用root也可以保留数据卸载，但是不想写那个shizuku的adb权限的，所以就将就用吧。没有备份数据的功能，已经有很成熟的软件了酷安很多，所以就没加。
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

## 兼容性

**目前只在 HyperOS 上测试通过，其他品牌暂未测试，不保证可以正常使用。** 需要 Android 7.0+（minSdk 24）和 Root 权限（Magisk、KernelSU、APatch 等）。

使用前请先备份重要数据。保留数据卸载底层执行 `pm uninstall -k --user <用户> '<包名>'`，`-k` 只能保证保留数据目录，缓存和 ART profile 仍可能被系统清理。

## 关于这个项目

这是用**大肥鱼**写的。我不是程序员，不会写代码，代码、脚本和文档主要都是在它的帮助下一点点完成的。肯定有不够好的地方，请多包涵，也欢迎指正。

## 主题与致谢

软件的主题部分参考并取材于这两个开源项目：

- [EasyBangumi](https://github.com/easybangumiorg/EasyBangumi)
- [Monica](https://github.com/Monica-Pass/Monica)

很感谢两个项目的作者愿意分享。没有事先征求同意就借用了主题设计，**非常抱歉**；如果给项目或作者带来困扰，请联系我调整或删除。

## 下载与安装

安装包放在 [Releases](https://github.com/442294252/dafeiyu-uninstall/releases) 里。当前版本是 **1.5**（versionCode 17）。后续升级需要沿用同一把签名私钥，否则无法覆盖安装旧版本。

## 从源码构建

需要 JDK 21、`aapt`、`zipalign`、`apksigner`，以及 `tools/android.jar` 和 `tools/r8.jar`（不随仓库提供）。签名凭据从环境变量读取：

```bash
KEYSTORE_PASS='你的库口令' bash build.sh
```

可选变量：`KEYSTORE`（默认 `keepuninstall.keystore`）、`KEY_ALIAS`（默认 `deiyu`）、`KEY_PASS`（默认与库口令相同）。签名私钥、`build/`、`tools/` 和 APK 均已被 `.gitignore` 排除，不会提交到仓库。
