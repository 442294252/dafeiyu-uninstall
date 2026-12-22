# 大肥鱼卸载（com.deiyu.ahri）1.5

当前版本 `versionName=1.5`、`versionCode=17`。

Root 下管理应用数据的卸载工具。界面参考
[Monica-Pass/Monica](https://github.com/Monica-Pass/Monica) 的设置页：

- 海洋蓝主色 `#1565C0`，浅紫卡片 `#F4ECF7`，近白底 `#FAFBFF`
- 28dp 大圆角分组卡片，组内 2dp 间隙，首尾 24dp/4dp 圆角
- 分组标题、蓝色图标、Material 3 Expressive 风格按钮与底部弹层
- 顶部渐变主卡片（花瓣徽章 + 盾牌 + 状态副标题）
- 图标来自 Material Symbols Rounded

## 功能

- **保留数据卸载**：`pm uninstall -k --user <用户> '包名'`
- **不保留数据卸载**：`pm uninstall --user <用户> '包名'`
- **冻结应用**：`pm disable-user --user <用户> '包名'`
- **启用应用**：`pm enable --user <用户> '包名'`
- **双开**：`pm install-existing --user 999 '包名'`
- **用户切换**：`0`（主空间）/ `999`（XSpace / Multi-App 等双开空间）
- 应用列表按当前用户读取：`pm list packages --user U` 与 `-u`
- 支持搜索、隐藏系统应用、只看已卸载但保留数据的应用
- 搜索框直接点击即可聚焦输入（v3 修复了 ListView 头部 EditText 的焦点问题）
- 已冻结的应用会在列表里标记「已冻结」，再次点击应用即可启用
- 应用列表每行标题右侧显示读取到的版本号（`PackageInfo.versionName`，
  自动加 `v` 前缀）；读取不到时留空
- 点开应用后的操作面板顶部同样显示「版本 vX · 用户」；已卸载提示框也会带版本
- 操作面板新增三个跳转项：
  - **应用管理**：用 `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` 打开系统应用信息页
  - **MT 管理器**：优先打开 `bin.mt.plus`；未检测到时再打开 `bin.mt.plus.canary`
  - **Play 商店**：用 `market://details?id=<包名>` 在 `com.android.vending` 里查看该应用
- 首页「用户空间」和「应用」之间新增「应用商店」分组：
  - 第一行 **Play 商店**，点击打开 Google Play（`com.android.vending`）
  - 第二行「官方应用商店」，按手机品牌/已安装商店动态显示和打开：
    - 小米：`com.xiaomi.market` → 小米应用商店
    - ColorOS（OPPO/realme）：`com.heytap.market`，备用 `com.oppo.market` → ColorOS应用商店
    - 一加：`com.oneplus.market`，备用 `com.heytap.market` → 一加应用商店
    - 华为：`com.huawei.appmarket` → 华为应用市场
    - 荣耀：`com.hihonor.appmarket`，备用 `com.huawei.appmarket` → 荣耀应用市场
    - vivo/iQOO：`com.bbk.appstore` → vivo应用商店
    - 三星：`com.sec.android.app.samsungapps` → 三星应用商店
    - 其他未知品牌：检测已安装的系统商店（包括应用宝 `com.tencent.android.qqdownloader`），
      检测到哪个就打开哪个；都没有时显示「未检测到可用的系统应用商店」
    - 检测不到品牌商店时，也会回退到已安装的已知商店
- 卸载后列表会显示「已卸载」条目，点击可看数据位置 `/data/user/U/<包名>`
- **找回系统预装软件**：没有单独的找回入口；已卸载列表里系统预装应用的
  行右侧直接显示「找回」按钮，点击后先弹出二次确认（取消 / 确认找回）
- 找回时会依次执行：
  `pm unhide --user U <包名>` → `pm install-existing --user U <包名>` → `pm enable --user U <包名>`，
  最后用 `pm path --user U <包名>` 校验是否恢复，结果弹窗显示命令与输出
- 每次执行都显示命令、退出码和原始输出
- **主题**：主界面「大肥鱼卸载」页右下角有调色盘悬浮按钮；点击后右侧紧贴
  屏幕边缘出现一列竖排配色条（像筷子一样从上到下排）。每个条目显示两个
  叠放的圆形色块（主色 + 浅色/夜间色）和配色名，选中项有强调色底、描边与勾
  - 共 13 套：莫奈、海洋蓝、青玉绿、藤萝紫、樱雾粉、藕荷紫、日落橙、森林绿、
    科技紫、松烟墨、赤霞红、海盐蓝、薄荷青
  - 莫奈：Android 12+ 读取系统动态色；Android 8.1-11 回退为壁纸取色；
    更低版本使用默认莫奈板
  - 青玉绿 / 藤萝紫：色值来自 EasyBangumi 的 `V2ThemeController.kt`
  - 海洋蓝 / 日落橙 / 森林绿 / 科技紫：来自 Monica 的 `ui/theme/Color.kt`
  - 樱雾粉 / 藕荷紫 / 松烟墨 / 赤霞红 / 海盐蓝 / 薄荷青：自行搭配
  - 点击配色后竖条不关闭、不弹提示，主界面当场换色；竖条本身只更新选中
    底色、描边和字重，不重建列表，所以不会跳动
  - 未选中主题名用较细字重（350），选中后换成 semibold（600）
- 右下角主题按钮和调色盘图标使用 Material Symbols Rounded 的 `palette`

## 找回系统预装软件说明

- 找回列表就是主列表里「已卸载」的条目（`pm list packages -u --user U`
  减去 `pm list packages --user U`，包含被 `pm hide` 隐藏和被
  `pm uninstall --user U` 移除的包），不再单独做页面或入口。
- 只有 `FLAG_SYSTEM` 的系统预装应用会显示「找回」按钮；普通第三方应用
  不显示按钮。
- 系统预装应用点「找回」后先弹出确认框（取消 / 确认找回），确认后执行上面
  的三步并校验；APK 仍在 `/system`、`/system_ext`、`/product` 等位置的
  预装应用通常能恢复。
- 如果第三方应用或预装应用彻底卸载且安装包已不存在，`install-existing`
  也找不回；普通第三方应用只能重装原 APK 来恢复数据。
- Scene 截图提到的 `/data/system/users/U/package-restrictions.xml` 是用户
  限制文件，本版不在界面里自动删除它。

## 主题说明

- 主题按钮固定在主界面右下角。点击后，右侧边缘出现一列竖向配色条；
  再点一次按钮收起。
- 竖条是单独的透明浮层：不压暗主界面，不与主题按钮抢点击；对右侧竖条的
  点击只改变主界面配色和条目选中状态，不重建竖条本身，所以不会晃动。
- 打开/收起主题竖条有从右侧滑入滑出的动画；整列有 1dp 细描边，每个主题
  条目（包括未选中项）也有 1dp 圆角描边，选中项用主色描边与容器底色。
- 每个条目显示 EasyBangumi 风格的两个叠放圆点 + 配色名；选中项有强调色
  容器底、描边和勾。未选中名称字重约 350，选中后为 600（稍微变粗）。
- 13 套配色：

  | 名称 | 主色 | 容器/选中 | 背景 | 来源 |
  | --- | --- | --- | --- | --- |
  | 莫奈 | 系统动态取色 | 系统动态取色 | 系统动态取色 | Material You |
  | 海洋蓝 | `#1565C0` | `#E3F2FD` | `#F8FBFE` | Monica |
  | 青玉绿 | `#147A63` | `#D2F4E8` | `#FBFAF7` | EasyBangumi `jade` |
  | 藤萝紫 | `#7655AD` | `#ECE1FF` | `#FBFAF7` | EasyBangumi `wisteria` |
  | 樱雾粉 | `#B04A6E` | `#FFDDE8` | `#FFF7FA` | 自定义 |
      | 藕荷紫 | `#81639B` | `#EEE3F7` | `#FBF8FE` | 自定义 |
  | 日落橙 | `#FF7043` | `#FFE0D6` | `#FFF8F2` | Monica |
  | 森林绿 | `#2E7D32` | `#E8F5E9` | `#F9FBF8` | Monica |
  | 科技紫 | `#7B1FA2` | `#F3E5F5` | `#FCF8FD` | Monica |
    | 松烟墨 | `#3F4A5A` | `#E3E8F0` | `#F7F8FA` | 自定义 |
  | 赤霞红 | `#A8324A` | `#FFDDE3` | `#FFF7F8` | 自定义 |
  | 海盐蓝 | `#3B7EA1` | `#D9EEF7` | `#F7FBFD` | 自定义 |
  | 薄荷青 | `#1F8A80` | `#D5F3EF` | `#F6FCFB` | 自定义 |
  
- 青玉绿、藤萝紫的浅色圆使用 EasyBangumi 的夜间 accent（`#72DCC0`、
  `#E2C8FF`），卡片/中性色使用它的 surfaceMuted `#F3F1ED` 与文字色
  `#171614` / `#716E68`。
- 莫奈在 Android 12+ 用 `android.R.color.system_accent1_*`、
  `system_neutral1_*`、`system_neutral2_*` 构建；Android 8.1-11 用
  `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)` 的主色生成；更低版本
  使用默认莫奈板。
- 主题偏好持久化保存；点击配色后立即生效。

## 双开说明

双开空间在系统里就是另一个 Android 用户，MIUI 的 XSpace、OnePlus 的
Multi-App、ColorOS 的多空间一般使用用户 `999`。

- 只有系统已存在用户 `999` 时，「双开」才可点；否则该项会变灰，
  提示先在系统「应用双开」里开启任意应用再刷新。
- 它把用户 0 已有的 APK 安装到用户 999，并创建独立数据目录。
- 部分 ROM 的双开管理器有自己的注册表，如果命令执行成功但系统双开界面没
  显示，需要在系统的应用双开入口里再确认；这属于 ROM 管理层的限制。
- 在用户选择器里切到 `999` 后，可以用两种卸载方式移除双开副本。

## 其它命令

- 系统应用从某用户移除后恢复：
  `su -c "cmd package install-existing --user <用户> <包名>"`
- 重装同签名、同包名的 APK 会重新挂载保留下来的数据。

## Root 与限制

- 需要 root（Magisk / KernelSU / APatch 等）。
- 设备管理器、设备所有者、工作资料策略会阻止卸载，输出里会显示
  `Failure [DELETE_FAILED_...]`，需先解除对应限制。
- `-k` 只保证数据目录保留；缓存或 ART profile 可能由系统清理，重要数据建议
  先备份。
- 用户 999 不是标准 Android 自动创建的用户；没有系统双开功能时不会存在。

## 图标与素材

- 启动图标：恢复为 1.4 原版的大肥鱼图标（青色渐变圆角底、白色鱼身 +
  向下箭头）。
- 界面图标：Google Material Symbols Rounded（Apache-2.0），包括主题的
  palette 调色盘图标。
- 花瓣徽章由脚本生成；主题取色方案参考 Monica 的 `ui/theme/Color.kt` 与
  EasyBangumi 的 `v2/theme/V2ThemeController.kt`。

## 重新编译

依赖：`tools/android.jar`（Android 14 / API 34）、`tools/r8.jar`（d8），以及
`aapt`、`zipalign`、`apksigner`、JDK 21。直接运行：

```bash
bash build.sh
```

签名密钥是本地文件，已被 `.gitignore` 排除，不会提交到仓库。构建时通过环境变量
传入凭据：`KEYSTORE`（默认 `keepuninstall.keystore`）、`KEY_ALIAS`（默认
`deiyu`）、`KEYSTORE_PASS`，以及可选的 `KEY_PASS`（默认与库口令相同）。

```bash
KEYSTORE_PASS='你的库口令' bash build.sh
```

后续升级请沿用同一把签名私钥，否则新版本无法覆盖安装旧版本。
