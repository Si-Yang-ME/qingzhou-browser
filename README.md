# 轻舟浏览器 · QingzhouBrowser

一个“麻雀虽小、五脏俱全”的原生 Android 浏览器：**Java + XML View + AndroidX/Material 3 + 系统 WebView**，一套代码覆盖手机、折叠屏、平板与手表。

![轻舟浏览器多端界面预览](docs/ui-preview.png)

> 上图是根据实际布局资源绘制的**界面示意图**，用于展示四套自适应布局的结构与视觉语言，并非真机截图。实际界面以设备渲染为准。

---

## 为什么是“轻舟”

- **原生到底**：没有 Kotlin、没有 Compose、没有跨端框架，也不是套壳 WebView 页面，整个外壳都是标准 Android View 体系。
- **核心功能齐全**：多标签、地址栏智能解析、本地起始页、书签、历史、下载管理、页内查找、网页分享、桌面模式、无图模式、深色与动态取色，一个都不少。
- **自己会适应**：默认、`sw600dp`、`sw900dp` 三档响应式布局，加上手表专用界面，按窗口宽度自动切换，而不是按设备型号写死。
- **克制的隐私观**：不使用第三方统计 SDK，不申请定位/相机/麦克风，不允许网页访问本地文件，不绕过 SSL 错误。

---

## 功能特性

### 浏览内核
| 模块 | 说明 |
| --- | --- |
| 渲染内核 | 系统 `android.webkit.WebView`，随系统 WebView 更新 |
| 多标签 | 最多 12 个标签；支持标签弹层切换、关闭、新建；标签列表与当前索引持久化，退出重进可恢复 |
| 地址栏 | 纯 URL / 裸域名 / `localhost` / IP 自动补全协议；其余输入转为搜索；支持回车直达 |
| 导航 | 后退、前进、主页、刷新、停止加载，带加载进度条与 favicon |
| 起始页 | 内置 `about:home` 本地页面：无 JavaScript、带 CSP、搜索框 + 快捷入口 + 最近书签，浅色/深色自适应 |
| 页内查找 | 调用 `WebView.findAllAsync`，上一个/下一个、匹配计数、关键词高亮 |
| 分享与外链 | 系统分享面板分享当前链接；用外部浏览器打开当前页面（可配置） |
| 下载 | 基于 `DownloadManager`，通知栏进度、完成后点击打开；透传 UA 与 Cookie；兼容 Scoped Storage |
| 自动更新 | 每次启动从 GitHub Releases 检查稳定版；菜单与设置页支持手动检查；发现新版本弹窗提示，下载 APK 后经 FileProvider 拉起系统安装器；可在设置中关闭自动检查 |
| 上传 | `WebChromeClient.onShowFileChooser` + `ActivityResultLauncher` 接入系统文件选择器 |
| 弹窗 | 支持 `target="_blank"` 与 `window.open`，且仅响应用户手势（避免恶意自动弹窗） |

### 内容与数据
| 模块 | 说明 |
| --- | --- |
| 书签 | SQLite 持久化、标题与 URL 去重、可重命名、可一键收藏/取消 |
| 历史 | SQLite UPSERT 记录访问次数，自动保留最近 1000 条，支持逐条删除与清空 |
| 下载记录 | 记录最近 100 个下载任务 ID，在“下载”页展示进度、大小与时间 |
| 设置 | 搜索引擎（必应 / 百度 / Google / DuckDuckGo）、外观主题（跟随系统 / 浅色 / 深色）、保存历史、阻止第三方 Cookie、桌面模式、页面缩放、无图模式、安全浏览、启动自动检查更新 |
| 数据清理 | 一键清除 Cookie、WebStorage、表单数据、HTTP 认证信息、历史与标签缓存 |

### 自动更新（v1.1.0 起）

- 每次启动异步查询 `https://api.github.com/repos/Si-Yang-ME/qingzhou-browser/releases/latest`，只接受稳定版（跳过草稿与预发布）；网络异常时静默跳过，不打扰浏览。
- 标签遵循 Linux 内核风格 `v<主版本>.<次版本>[.<补丁>]`：初始版本省略补丁位 `0`（如 `v1.0`、`v1.1`），补丁版本写 `v1.1.1`，候选版本写 `v1.2-rc1` 且不会触发更新提示。
- 发现更新时弹窗展示版本号与更新日志，点击下载后由 `DownloadManager` 下载到应用外部私有目录，完成后经 `FileProvider` 拉起系统安装器；仅接受本项目 GitHub Releases 的 HTTPS APK 链接。
- 主菜单与设置页均提供“检查更新”，可在设置中关闭“启动时自动检查更新”。

### 多端自适应
| 断点 / 形态 | 布局资源 | 导航方式 | 说明 |
| --- | --- | --- | --- |
| 手机 / 默认（`< 600dp`） | `layout/` | 底部 5 键导航 | 顶栏地址区 + 网页区 + 底栏（后退/前进/主页/标签/书签历史） |
| 折叠屏 / 小屏平板（`sw600dp`） | `layout-sw600dp/` | 左侧导航轨（80dp） | 导航轨含设置入口，内容区占满剩余宽度 |
| 平板 / 宽屏（`sw900dp`） | `layout-sw900dp/` | 导航轨 + 可收起三栏 | 导航轨 + 阅读区 + 侧栏（书签与最近访问），侧栏可一键收起 |
| 手表（`UI_MODE_TYPE_WATCH` 或最小宽度 `< 280dp`） | `*_watch.xml` + `item_library_watch.xml` | 极简 4 键底栏 | 点击标题打开地址输入；书签/历史/下载与设置均有独立紧凑布局 |

补充说明：
- 系统栏通过 `WindowCompat.setDecorFitsSystemWindows(false)` + `WindowInsetsCompat` 处理，适配刘海/挖孔屏与手势导航，并随深浅色切换状态栏图标。
- 使用 Material 3 DayNight 主题；支持“跟随系统 / 浅色 / 深色”手动切换，切换后本地起始页即时刷新；Android 12+ 自动启用动态取色（DynamicColors）。
- 字号、触控尺寸、边距通过 `values` / `values-sw600dp` / `values-sw900dp` 的 `dimens.xml` 分级放大。

### 安全与隐私
- 默认禁用 `setAllowFileAccess(false)` 与 `setAllowContentAccess(false)`，网页无法读取本地文件。
- 混合内容策略为 `MIXED_CONTENT_NEVER_ALLOW`，降级 HTTP 资源直接阻止。
- 开启 Safe Browsing（可于设置关闭）；SSL 证书错误时一律 `handler.cancel()`，不提供“继续访问”。
- 非 `http/https` 等安全协议的跳转在 `shouldOverrideUrlLoading` 中拦截；地址栏永不执行 `javascript:`、`file:`、`content:` 等危险协议。
- 网页权限请求（摄像头/麦克风等）与定位请求一律拒绝；文件选择必须由用户主动触发。
- 渲染进程异常退出时（`onRenderProcessGone`）自动回收并重建标签，避免整个浏览器崩溃。
- 不包含统计、广告、推送 SDK；不采集、不上传任何用户数据。
- 本地起始页为静态 HTML，不含脚本并带严格 CSP。

---

## 技术栈

| 项 | 取值 |
| --- | --- |
| 语言 | Java 17（source/target compatibility） |
| 最低系统 | Android 8.0（API 26） |
| 目标 / 编译 SDK | API 35 |
| UI | XML View + AppCompat 1.7.0 + Material 1.12.0 + RecyclerView 1.3.2 |
| WebView 扩展 | androidx.webkit 1.12.1 |
| 持久化 | `SharedPreferences` + `SQLiteOpenHelper` + `DownloadManager` |
| 构建 | Gradle Wrapper 8.9 + Android Gradle Plugin 8.7.3 |
| 测试 | JUnit 4.13.2（纯 JVM 单元测试） |

---

## 工程结构

```text
qingzhou-browser/
├── app/
│   ├── build.gradle
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/siyang/qingzhou/
│       │   │   ├── MainActivity.java        # 浏览器主壳：标签、WebView 配置、地址栏、查找、下载、侧栏
│       │   │   ├── LibraryActivity.java     # 书签 / 历史 / 下载 三合一管理页
│       │   │   ├── SettingsActivity.java    # 设置与数据清理
│       │   │   ├── TabsSheet.java           # 标签切换底部弹层
│       │   │   ├── LibraryAdapter.java      # 通用列表适配器（含手表行布局）
│       │   │   ├── BrowserTab.java          # 标签模型
│       │   │   ├── TabStore.java            # 标签 JSON 序列化/容错恢复
│       │   │   ├── UrlUtils.java            # 输入规范化、URL 判断、文件名清洗
│       │   │   ├── SearchEngine.java        # 搜索引擎枚举与编码
│       │   │   ├── HomePage.java            # 本地起始页 HTML 生成
│       │   │   ├── Prefs.java               # SharedPreferences 封装
│       │   │   ├── BrowserDatabase.java     # 书签与历史 SQLite
│       │   │   ├── Bookmark / HistoryItem / LibraryItem.java
│       │   │   ├── UiUtils.java             # Edge-to-Edge、主题模式、手表判断、格式化
│       │   │   ├── UpdateChecker.java       # GitHub Releases 检查与版本比较
│       │   │   ├── UpdateInfo.java          # 更新信息模型
│       │   │   ├── UpdateInstaller.java     # 更新 APK 下载与安装
│       │   │   ├── UpdateDownloadReceiver.java # 更新下载完成广播
│       │   │   └── QingzhouApp.java         # Application：主题与动态取色
│       │   └── res/
│       │       ├── layout/                  # 默认手机 + 手表 + 公共子布局
│       │       ├── layout-sw600dp/          # 折叠屏 / 小平板：导航轨
│       │       ├── layout-sw900dp/          # 平板 / 宽屏：三栏
│       │       ├── drawable/                # 自绘矢量图标与背景
│       │       ├── xml/                     # FileProvider 更新文件路径
│       │       ├── values/ values-night/    # 颜色、主题、字号、字符串
│       │       ├── values-sw600dp/          # 大屏尺寸
│       │       └── values-sw900dp/          # 宽屏尺寸
│       └── test/java/com/siyang/qingzhou/   # 5 个测试类，32 个单元测试
├── docs/ui-preview.png
├── gradle/wrapper/                          # Gradle 8.9 Wrapper
├── build.gradle
├── settings.gradle
└── gradle.properties
```

---

## 构建与运行

### 环境要求
- JDK 17 及以上（开发环境使用 OpenJDK 20 运行 Gradle 8.9）
- Android SDK Platform 35 与 Build-Tools（命令行工具即可）
- 通过 Android Studio 打开工程，或配置 `ANDROID_HOME` 后用命令行构建

### 命令行构建

```bash
# 1. 调试包
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 2. 单元测试
./gradlew testDebugUnitTest
# 报告：app/build/reports/tests/testDebugUnitTest/index.html

# 3. Lint 静态检查
./gradlew lintDebug
# 报告：app/build/reports/lint-results-debug.html
```

安装到已连接的设备或模拟器：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> **发布包说明**：仓库内未包含签名密钥与正式签名 APK（`.gitignore` 亦忽略 `*.apk` / `*.jks`）。如需对外分发，请在 `app/build.gradle` 中配置自己的 `signingConfigs` 后执行 `./gradlew assembleRelease`，密钥请自行妥善保管、切勿提交。

### 首次联网与仓库配置
工程使用标准 `google()` / `mavenCentral()` / `gradlePluginPortal()` 仓库，首次构建需要联网下载 Gradle 8.9、AGP 与 AndroidX 依赖。工程未在 `local.properties` 中硬编码 SDK 路径，请由本机 `ANDROID_HOME` 或 Android Studio 自动生成。

---

## 测试与质量

本工程在交付前完成以下验证（全部通过）：

| 检查项 | 结果 |
| --- | --- |
| `assembleDebug` | 构建成功，生成约 5.6 MB 的 Debug APK；包名 `com.siyang.qingzhou`，`versionName 1.1.0`（`versionCode 2`） |
| `testDebugUnitTest` | **32 个单元测试全部通过**（5 个测试类） |
| `lintDebug` | **0 Error**（仍保留少量 Warning，主要是未用资源、SmallSp、Overdraw 等样式建议） |

单元测试覆盖：
- `UrlUtilsTest`（11）：URL 保留、裸域名补 `https://`、`localhost`/IP 补 `http://`、纯文本转搜索、四种搜索引擎、危险协议永不执行、空白与首页别名、`prettyUrl`、`hostOf`、`sanitizeFileName` 等。
- `SearchEngineTest`（4）：ID 解析与未知回退、中文查询编码、各引擎查询参数、搜索地址合法性。
- `HomePageTest`（5）：无脚本与 CSP、表单 `GET` 提交、百度 `wd` 参数、深色模式类名、书签标题/URL 转义、非 Web 书签过滤、空标题回退。
- `TabStoreTest`（5）：序列化往返、损坏 JSON 容错、越界索引夹紧与非法条目跳过、标签数量上限、空标题处理。
- `UpdateCheckerTest`（7）：Linux 风格版本比较、`-rc` 预发布排除、非法标签拒绝、GitHub Releases JSON 解析、草稿/预发布过滤、非 HTTPS 或外部域名 APK 拒绝。

**验证边界**：当前构建环境为无图形界面的 Linux 容器，未连接 Android 真机或模拟器，因此上述结果来自编译、JVM 单元测试与 Android Lint，**尚未进行真机交互与多设备界面实测**。

---

## 已知限制

- 仅支持 `http` / `https` 网页；`file://` 与 `content://` 页面不对网页开放（出于安全考虑）。
- 未实现书签导入/导出、阅读模式、广告拦截、密码管理与多窗口分屏。
- 下载记录仅保留最近 100 条 ID；历史仅保留最近 1000 条。
- 自动更新仅面向 GitHub Releases 的 HTTPS APK 资产，首次安装更新需在系统设置中允许“安装未知应用”；发布版签名与混淆需自行配置。
- 手表界面以 Wear 独立应用方式声明（`com.google.android.wearable.standalone=true`），但仍使用完整 APK 内置的 WebView，实际体验取决于手表设备的 WebView 支持情况。

---

## 许可

本工程为个人学习与自用项目，未附带开源许可证文件；如需开源，请先补充 `LICENSE`。
