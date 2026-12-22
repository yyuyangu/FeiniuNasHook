# Feiniu NAS Hook

在支持的 ColorOS 设备上启用相册和设备空间的飞牛 NAS 私有云连接与备份，并兼容 Root 后 `cryptoeng` 拒绝提供 token 解密 prefix 的问题。

> 本项目与 OPPO、一加、ColorOS、飞牛官方均无隶属关系。仅用于访问你自己拥有或明确获授权管理的 NAS。

## 功能

- 解锁设备空间的飞牛插件入口。
- 解锁 ColorOS 相册的飞牛 NAS 功能标志。
- 原始 `cryptoeng` 路径成功时完全保留原行为；仅在其未返回 prefix 或加载失败时，使用应用自身的公开 prefix 兜底。
- 提供独立设置页，显示模块版本、检查 GitHub Releases、查看更新说明及下载新版 APK。
- 不读取、打印或保存账号、密码、access token、refresh token。
- 不伪造 NAS 设备、不伪造登录状态、不绕过服务端认证。

## 已验证环境

以下是本项目的实测范围，不代表所有相近版本均可使用：

| 组件 | 已验证版本 |
| --- | --- |
| 手机系统 | PKR110 / ColorOS 16.0.2.400 / Android 16（API 36） |
| 设备空间 | `com.heytap.mydevices` 17.25.20 |
| 相册 | `com.coloros.gallery3d` 17.24.14 |
| 设备快连 | 需使用能正确接收飞牛登录广播的版本 |
| LSPosed | 支持传统 Xposed API 82 的可用版本 |

不同系统、相册或设备空间版本可能重排混淆名称。遇到问题时请先查看[适配说明](docs/COMPATIBILITY.md)。

## 安装

1. 从 [Releases](../../releases) 下载已签名 APK。
2. 安装模块，在 LSPosed 中启用。
3. 将作用域设置为 **设备空间**（`com.heytap.mydevices`）与 **相册**（`com.coloros.gallery3d`）。
4. 强停这两个应用后重新打开，或重启手机。
5. 在设备空间发现 NAS，通过官方登录流程完成绑定。
6. 进入相册的私有云/NAS 备份页面，按需开启自动备份。

更新模块时不要清除设备空间或相册的数据。安装更新后，强停相关应用使新代码生效。

## 检查更新

打开模块的启动器图标即可检查更新。默认更新源为：

```text
https://github.com/yyuyangu/FeiniuNasHook
```

检查更新使用 GitHub 公共 Releases API，仅在手动点击时联网。发现新版本后，可打开 Release 或 APK 下载链接；模块不会静默下载或安装任何文件。

Fork 的维护者应修改 `UpdateConfig.java` 中的默认仓库地址后重新构建。普通用户也可以在设置中填写其他公开仓库，保存的地址优先于内置默认值。

## 构建

需要 JDK 17 和 Android SDK 34。仓库包含 Gradle Wrapper：

```bash
./gradlew testReleaseUnitTest assembleDebug
```

Debug 产物：

```text
app/build/outputs/apk/debug/app-debug.apk
```

`assembleRelease` 默认生成未签名 APK。正式版本必须始终使用同一私有签名密钥，才能覆盖升级。不要将签名文件、密码或 token 提交到 Git。

## 发布流程

1. 同步 `app/build.gradle.kts` 与 `app/src/main/AndroidManifest.xml` 的 `versionCode`、`versionName`。
2. 填写 Release 更新说明，提交并推送代码。
3. 创建 `vX.Y.Z` 标签的 Release，上传名为 `FeiniuNasHook.apk` 的已签名安装包。
4. 旧版模块会比较 Release 标签版本，显示更新说明和下载入口。

详见[维护与发布](docs/RELEASING.md)。

## 安全与隐私

- 唯一新增权限为 `INTERNET`，用于用户主动触发的 GitHub 更新检查。
- 不包含统计、广告、远程配置、自动下载或自动安装。
- token 解密始终在宿主应用原进程内完成；本项目不导出 token。
- 源码日志可能包含宿主应用已有的连接状态。公开提交日志前，请检查并遮盖设备标识、账号和内网地址等私人信息。
- 本项目不会把官方 OPPO 云数据迁移到 NAS；私有云备份仍由相册和设备空间内置功能完成。

## 问题反馈

提交 Issue 时请附上手机系统版本、相册版本、设备空间版本、模块版本、复现步骤，以及**脱敏后的** LSPosed 日志。不要提交账号、密码、完整 token 或私人文件。

## 致谢

token prefix 的兼容策略参考了 MIT 许可的 [Costben/coloros-feiniu-bridge](https://github.com/Costben/coloros-feiniu-bridge)。本项目没有复制其实现，保留独立的功能入口适配与界面代码。

## 许可证

[MIT](LICENSE)
