# 大肥鱼卸载

一款 Android 上的 Root 应用管理工具，**核心功能是保留数据卸载**：卸载应用时留下它的数据，之后重装同签名、同包名的应用，还能接着用原来的数据。底层执行的是 `pm uninstall -k --user <用户> '<包名>'`。

支持 Android 7.0+（minSdk 24），需要 Root（Magisk、KernelSU、APatch 等）。

## 功能

- **保留数据卸载**：卸载应用，但保留它的数据目录
- **普通卸载**：把应用连同数据一起删除
- 冻结 / 启用应用；系统支持双开时，可管理用户 999 的双开空间
- 找回被卸载的系统预装应用；查看已卸载但还保留数据的应用
- 搜索、隐藏系统应用、只看保留数据的条目，列表显示应用版本
- 13 套主题；可以快捷打开系统应用管理、MT 管理器和 Play 商店
- 每次操作都会显示命令、退出码和原始输出

使用前请先备份重要数据。`-k` 只能保证保留数据目录，缓存和 ART profile 仍可能被系统清理。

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
