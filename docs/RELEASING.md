# 维护与发布

## 固定签名

正式发布必须始终使用同一个签名密钥，否则老用户无法覆盖升级。签名密钥和密码只放在维护者本地或 GitHub Actions Secrets 中，绝不能提交到仓库。

推荐秘密名称：

- `ANDROID_SIGNING_KEYSTORE_BASE64`
- `ANDROID_SIGNING_STORE_PASSWORD`
- `ANDROID_SIGNING_KEY_PASSWORD`
- `ANDROID_SIGNING_KEY_ALIAS`

生成 Base64：

```bash
base64 -w 0 release.keystore > release.keystore.base64
```

该 Base64 内容本身也是秘密，不能公开。Debug 构建使用 Android 默认调试签名，不应作为正式发布。

## 每次发布

1. 修改 `app/build.gradle.kts` 和 `app/src/main/AndroidManifest.xml` 的版本号。`versionCode` 必须递增。
2. 更新 README 的实测范围、兼容说明及更新日志。
3. 执行 `./gradlew clean testReleaseUnitTest`。
4. 用正式密钥构建、签名并验证 APK：

   ```bash
   apksigner verify --print-certs FeiniuNasHook.apk
   ```

5. 在真机验证核心功能。
6. 创建 `vX.Y.Z` Release，标题可写 `Feiniu NAS Hook vX.Y.Z`，正文写清楚修复内容和适配版本。
7. 将安装包命名为 `FeiniuNasHook.apk` 上传。更新器优先寻找这个文件名，其次选择 Release 中第一个 APK。

## 更新检查约定

- 正常发布使用 `v1.2.0` 或 `1.2.0` 形式的标签。
- 预发布版本应在 GitHub Release 中勾选 **Pre-release**，默认不会推荐给普通用户。
- 草稿不会作为更新返回。
- 若发布热修复，仍应递增 `versionCode` 和 `versionName`，不能只替换同名 APK。
- 更新器只打开下载页面，不自动安装。用户需验证签名并主动安装。

## 收到兼容性 Issue

先确认模块版本、系统版本、宿主应用版本和复现步骤。请提交者脱敏日志。未经真实 APK 验证，不要仅凭旧版本的混淆类名猜测新 Hook 点。
