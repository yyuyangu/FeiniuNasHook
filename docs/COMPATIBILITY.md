# 兼容性与维护边界

## 当前实测版本

- 设备空间：`17.25.20`
- 相册：`17.24.14`
- 手机型号：PKR110
- ColorOS 16.0.2.400 / Android 16

“模块加载成功”不等于所有功能都适配成功。应分别验证设备空间登录、存储与网络信息、相册连接、浏览和自动备份。

## Hook 点与风险

### 相册

- `com.oplus.aiunit.vision.avb`：按 `feature_is_support_feiniu_nas` 精确匹配配置项。
- `com.oplus.aiunit.vision.s0d0.invoke()`：时间线功能标志的当前版本兜底。
- `com.oplus.aiunit.vision.xbd0.e()`：加载 token 解密 prefix；仅在确认 `b(String,String):String` 同时存在时安装。

`xbd0`、`s0d0` 是混淆名称，相册升级后可能变化。此时不要猜测新的短类名，应先反编译确认解密入口、日志 tag 和签名。

### 设备空间

- `com.heytap.mydevices.plugin.feiniu.FeiniuPlugin.e(...)`：插件入口。
- `aa.Pv.a()/b()`：能力检查。
- `com.trim.connectiondemo.utils.TokenDecryptor.obtainPresharedSecretForDecrypt()`：本地 prefix 加载。

`aa.Pv` 是混淆名称；其他两个类名在本版本中未混淆。版本升级后可能需要重新定位。

## 原始 prefix 优先

对两侧 prefix 加载器均先执行原方法。只有返回 `null`、空字符串或原方法失败时才提供兜底。不得在系统原始路径成功时覆盖其结果。

## 日志与隐私

不要记录 prefix、token、密码或完整账号。不要提交包含真实设备标识、NAS 登录信息的日志。测试应优先使用合成的版本与 Release 数据。

## 新增适配的最低验证

1. 编译及单元测试通过。
2. 不崩溃、不影响普通相册入口。
3. 未登录时不伪造已连接状态。
4. 官方登录流程可以完成。
5. 设备空间数据显示正常。
6. 相册实际读取 NAS 内容，并完成至少一次小文件备份验证。
7. 记录测试版本及未解决项。
