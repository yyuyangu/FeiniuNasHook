package com.example.feiniunas;

import android.util.Log;

import java.lang.reflect.Member;
import java.lang.reflect.Method;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 飞牛相册 NAS 备份解锁模块
 *
 * 核心发现（来自逆向 相册_17.24.14-oneplus.apk）：
 *   相册里 NAS 备份功能是【内置完整】的 —— FeiniuNasSDK、NasBackupManager、
 *   NasBackupTask、NasBackupConditionObserver、NasBackupSwitchProvider 全都在。
 *   唯一的闸门是配置开关 "feature_is_support_feiniu_nas"，默认 false。
 *
 * 调用链：
 *   TimelineTabFragment.<clinit> → s0d0.invoke()
 *     → avb.c(6, "feature_is_support_feiniu_nas", false)
 *       → avb.b(str, z, false)
 *         → ConfigAbility(/系统配置) 读取
 *
 * 所以 hook avb.b 一个方法，按字符串白名单返回 true，就能让整条链路通。
 * avb 是公共工具类（不在混淆范围），版本升级也稳。
 */
public class FeiniuNasHook implements IXposedHookLoadPackage {

    private static final String TAG = "FeiniuNasHook";

    // 相册
    private static final String PKG_GALLERY = "com.coloros.gallery3d";
    // 设备空间（飞牛插件宿主）
    private static final String PKG_MYDEVICES = "com.heytap.mydevices";

    // 相册侧的配置读取工具类（公共类，不混淆）
    private static final String CLS_CONFIG = "com.oplus.aiunit.vision.avb";

    /** 需要强制为 true 的配置项 */
    private static final String[] FORCE_TRUE_FLAGS = {
            "feature_is_support_feiniu_nas",
    };

    /** 只观察不改值：摸底阶段用 */
    private static final boolean OBSERVE_ONLY = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        String pkg = lpparam.packageName;

        if (PKG_GALLERY.equals(pkg)) {
            hookGallery(lpparam);
        } else if (PKG_MYDEVICES.equals(pkg)) {
            hookMyDevices(lpparam);
        }
    }

    // ---------------- 相册：解除 feature flag ----------------

    private void hookGallery(XC_LoadPackage.LoadPackageParam lpparam) {
        log("进入相册进程");

        // 1. avb.b(String, boolean, boolean) —— 所有 feature flag 的总出口
        try {
            Class<?> avb = XposedHelpers.findClass(CLS_CONFIG, lpparam.classLoader);
            log("找到配置类 " + CLS_CONFIG);

            XposedBridge.hookAllMethods(avb, "b", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Object[] args = param.args;
                    if (args == null || args.length < 1 || !(args[0] instanceof String)) {
                        return;
                    }
                    String key = (String) args[0];
                    if (!isForcedFlag(key)) {
                        return;
                    }
                    if (OBSERVE_ONLY) {
                        log("[观察] " + key + " 原值=" + (args.length > 1 ? args[1] : "?"));
                        return;
                    }
                    param.setResult(Boolean.TRUE);
                    log("[强制] " + key + " -> true");
                }
            });
            log("avb.b hook 安装成功");
        } catch (Throwable t) {
            logError("avb.b hook 失败", t);
        }

        // 2. avb.c(int, String, boolean) —— s0d0 等直接调用的是这个
        try {
            Class<?> avb = XposedHelpers.findClass(CLS_CONFIG, lpparam.classLoader);
            XposedBridge.hookAllMethods(avb, "c", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Object[] args = param.args;
                    if (args == null || args.length < 2 || !(args[1] instanceof String)) {
                        return;
                    }
                    String key = (String) args[1];
                    if (!isForcedFlag(key)) {
                        return;
                    }
                    if (OBSERVE_ONLY) {
                        log("[观察c] " + key + " 原值=" + (args.length > 2 ? args[2] : "?"));
                        return;
                    }
                    param.setResult(Boolean.TRUE);
                    log("[强制c] " + key + " -> true");
                }
            });
            log("avb.c hook 安装成功");
        } catch (Throwable t) {
            logError("avb.c hook 失败", t);
        }

        // 3. 兜底：直接 hook 时间线页里的 lazy 初始化 lambda
        hookTimelineFlag(lpparam);
        hookGalleryTokenPrefix(lpparam);
    }

    /** 相册 17.24.14：xbd0.e() 加载 prefix，xbd0.b(String,String) 解密 token。 */
    private void hookGalleryTokenPrefix(XC_LoadPackage.LoadPackageParam lpparam) {
        final String clsName = "com.oplus.aiunit.vision.xbd0";
        try {
            Class<?> clazz = XposedHelpers.findClass(clsName, lpparam.classLoader);
            Method prefixLoader = null;
            boolean decryptEntryFound = false;
            for (Method method : clazz.getDeclaredMethods()) {
                Class<?>[] parameters = method.getParameterTypes();
                if ("e".equals(method.getName()) && parameters.length == 0
                        && method.getReturnType() == String.class) {
                    prefixLoader = method;
                }
                if ("b".equals(method.getName()) && parameters.length == 2
                        && parameters[0] == String.class && parameters[1] == String.class
                        && method.getReturnType() == String.class) {
                    decryptEntryFound = true;
                }
            }
            if (prefixLoader == null || !decryptEntryFound) {
                log("相册 TokenDecryptor 契约不匹配，未安装 prefix fallback");
                return;
            }
            XposedBridge.hookMethod(prefixLoader, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Object original = null;
                    try {
                        original = param.getResult();
                    } catch (Throwable ignored) {
                        // 原始 cryptoeng 路径失败时进入相同 fallback。
                    }
                    if (original instanceof String && ((String) original).length() > 0) {
                        log("[相册 Token prefix] 系统原始路径成功，不修改");
                        return;
                    }
                    param.setResult("tRiM@2025#GwToken!sEcReT*kEy&vALu");
                    log("[相册 Token prefix] 原始路径为空或失败，已提供应用内置 prefix");
                }
            });
            log("相册 TokenDecryptor prefix fallback 安装成功: " + clsName);
        } catch (Throwable t) {
            logError("相册 TokenDecryptor prefix fallback 安装失败", t);
        }
    }

    /** 兜底方案：s0d0 是 TimelineTabFragment 里 lazy 的 Function0 */
    private void hookTimelineFlag(XC_LoadPackage.LoadPackageParam lpparam) {
        String[] candidates = {
                "com.oplus.aiunit.vision.s0d0",
        };
        for (String name : candidates) {
            try {
                Class<?> c = XposedHelpers.findClass(name, lpparam.classLoader);
                XposedBridge.hookAllMethods(c, "invoke", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (OBSERVE_ONLY) {
                            log("[观察s0d0] 返回=" + param.getResult());
                            return;
                        }
                        param.setResult(Boolean.TRUE);
                        log("[兜底] " + name + ".invoke -> true");
                    }
                });
                log("兜底 hook 安装成功: " + name);
            } catch (Throwable t) {
                log("兜底 hook 跳过 " + name + "（类不存在属正常）");
            }
        }
    }

    // ---------------- 设备空间：打开飞牛插件总开关 ----------------

    private void hookMyDevices(XC_LoadPackage.LoadPackageParam lpparam) {
        log("进入设备空间进程");

        // 飞牛插件的总开关：FeiniuPlugin.e(BX) → C7233Pv.a() / .b()
        // 类名 FeiniuPlugin 是真名（未混淆）；e() 是混淆后的短名，
        // 但它是该类里唯一的 public final boolean 方法，容易认。
        hookFeiniuPlugin(lpparam);

        // 源头的判定：aa.Pv（混淆名）
        // jadx 脱混淆后显示为 aa.C7233Pv，真实 DEX 名是 aa.Pv
        hookFeatureGate(lpparam);

        // 发现页点击后由 FNUtils.x/y 发送显式广播给 com.heytap.accessory，
        // 登录 WebView 属于 accessory，不属于设备空间。参考开源 Bridge：
        // 它只修复后续 token prefix，不接管这里的发现/登录 UI。
        hookDiscoveryLogin(lpparam);
        hookTokenPrefix(lpparam);
    }

    private void hookDiscoveryLogin(XC_LoadPackage.LoadPackageParam lpparam) {
        final String prefClass = "com.oplus.mydevices.feiniu.FNDeviceDiscoveryPreference";
        final String utilsClass = "com.oplus.mydevices.feiniu.FNUtils";
        try {
            Class<?> clazz = XposedHelpers.findClass(prefClass, lpparam.classLoader);
            XposedBridge.hookAllMethods(clazz, "a0", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Object device = XposedHelpers.getObjectField(param.thisObject, "z0");
                        boolean unsupported = (Boolean) XposedHelpers.callMethod(device, "isNotSupportNasVersion");
                        Object address = XposedHelpers.callMethod(device, "getIpv4Address");
                        Object port = XposedHelpers.callMethod(device, "getHttpsPort");
                        log("[发现页点击] unsupported=" + unsupported
                                + " address=" + address + " httpsPort=" + port);
                    } catch (Throwable t) {
                        logError("读取发现页设备状态失败", t);
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable()) {
                        logError("发现页点击原方法异常", param.getThrowable());
                    }
                }
            });
            log("发现页点击诊断安装成功");
        } catch (Throwable t) {
            logError("发现页点击诊断安装失败", t);
        }

        try {
            Class<?> clazz = XposedHelpers.findClass(utilsClass, lpparam.classLoader);
            for (final String method : new String[]{"x", "y"}) {
                XposedBridge.hookAllMethods(clazz, method, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (param.hasThrowable()) {
                            logError("登录广播发送异常: FNUtils." + method, param.getThrowable());
                        } else {
                            log("[登录广播] FNUtils." + method + " 已执行，目标=com.heytap.accessory");
                        }
                    }
                });
            }
            log("登录广播诊断安装成功");
        } catch (Throwable t) {
            logError("登录广播诊断安装失败", t);
        }
    }

    /**
     * 参考 Costben/coloros-feiniu-bridge：Root 后 cryptoeng 可能拒绝下发
     * token 解密所需的本地 prefix。保留原实现，仅在原方法未返回有效值时兜底。
     */
    private void hookTokenPrefix(XC_LoadPackage.LoadPackageParam lpparam) {
        final String clsName = "com.trim.connectiondemo.utils.TokenDecryptor";
        try {
            Class<?> clazz = XposedHelpers.findClass(clsName, lpparam.classLoader);
            Method target = null;
            for (Method method : clazz.getDeclaredMethods()) {
                if ("obtainPresharedSecretForDecrypt".equals(method.getName())
                        && method.getParameterTypes().length == 0
                        && method.getReturnType() == String.class) {
                    target = method;
                    break;
                }
            }
            if (target == null) {
                log("TokenDecryptor prefix 方法不存在，跳过兼容处理");
                return;
            }
            XposedBridge.hookMethod(target, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Object original = null;
                    try {
                        original = param.getResult();
                    } catch (Throwable ignored) {
                        // 原方法抛异常时也进入 fallback，与原开源项目的策略一致。
                    }
                    if (original instanceof String && ((String) original).length() > 0) {
                        log("[Token prefix] 系统原始路径成功，不修改");
                        return;
                    }
                    param.setResult("tRiM@2025#GwToken!sEcReT*kEy&vALu");
                    log("[Token prefix] 原始路径为空或失败，已提供应用内置 prefix（不读取 token）");
                }
            });
            log("TokenDecryptor prefix fallback 安装成功");
        } catch (Throwable t) {
            logError("TokenDecryptor prefix fallback 安装失败", t);
        }
    }

    /**
     * com.heytap.mydevices.plugin.feiniu.FeiniuPlugin.e(BX) -> true
     *
     * 整个飞牛插件是否加载的总开关：
     *   a(BX) 和 c(BX) 都写成 `return !e(bx) ? 空 : 飞牛模块`
     *   所以 e() 返回 false，飞牛功能连类都不会注册。
     */
    private void hookFeiniuPlugin(XC_LoadPackage.LoadPackageParam lpparam) {
        final String clsName = "com.heytap.mydevices.plugin.feiniu.FeiniuPlugin";
        try {
            Class<?> clazz = XposedHelpers.findClass(clsName, lpparam.classLoader);
            log("找到 " + clsName);

            // 找出所有返回 boolean 的 public 方法，逐个报告（方便日志确认）
            for (Method m : clazz.getDeclaredMethods()) {
                if (m.getReturnType() == boolean.class && java.lang.reflect.Modifier.isPublic(m.getModifiers())) {
                    log("  候选 boolean 方法: " + m.toGenericString());
                }
            }

            // e 是混淆名，但类里只有这一个 public boolean 无参(单BX)方法
            XposedBridge.hookAllMethods(clazz, "e", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (OBSERVE_ONLY) {
                        log("[观察] FeiniuPlugin.e 被调用");
                        return;
                    }
                    param.setResult(Boolean.TRUE);
                    log("[强制] FeiniuPlugin.e() -> true");
                }
            });
            log("FeiniuPlugin.e hook 安装成功");
        } catch (Throwable t) {
            logError("FeiniuPlugin.e hook 失败", t);
        }
    }

    /**
     * aa.Pv（混淆名）的两个方法：
     *     a()  真正判定：ro.oplus.feiniunas.support + 三个包的 support_fn_nas
     *     b()  带缓存包装，首次调用会转调 a()
     *
     * 这两个都由 FeiniuPlugin 之外的类也用（C7000Gv / C7441Xv / FNScannerImpl），
     * 所以两边都兜住。
     */
    private void hookFeatureGate(XC_LoadPackage.LoadPackageParam lpparam) {
        final String clsName = "aa.Pv";
        try {
            Class<?> clazz = XposedHelpers.findClass(clsName, lpparam.classLoader);
            log("找到 " + clsName);

            for (Method m : clazz.getDeclaredMethods()) {
                log("  aa.Pv 方法: " + m.toGenericString());
            }

            for (final String name : new String[]{"a", "b"}) {
                try {
                    XposedBridge.hookAllMethods(clazz, name, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (OBSERVE_ONLY) {
                                log("[观察] aa.Pv." + name + "() 被调用");
                                return;
                            }
                            param.setResult(Boolean.TRUE);
                            log("[强制] aa.Pv." + name + "() -> true");
                        }
                    });
                    log("aa.Pv." + name + " hook 安装成功");
                } catch (Throwable t) {
                    logError("aa.Pv." + name + " hook 失败", t);
                }
            }
        } catch (Throwable t) {
            logError("aa.Pv hook 失败（混淆名，版本变则失效）", t);
        }
    }

    // ---------------- 工具 ----------------

    private boolean isForcedFlag(String key) {
        if (key == null) return false;
        for (String f : FORCE_TRUE_FLAGS) {
            if (f.equals(key)) return true;
        }
        return false;
    }

    private static void log(String msg) {
        XposedBridge.log(TAG + ": " + msg);
    }

    private static void logError(String msg, Throwable t) {
        XposedBridge.log(TAG + ": " + msg + " -> " + Log.getStackTraceString(t));
    }
}
