# 轻舟浏览器 · QingzhouBrowser

一个“麻雀虽小、五脏俱全”的原生 Android 浏览器：**Kotlin + 自绘液态玻璃 View + 系统 WebView**，采用 iOS 26 Liquid Glass 风格视觉语言（通透蓝调磨砂、镜面高光、1dp 极细白边、单层胶囊与 iOS 系统色），全部可见控件本地自绘、零标准控件外观，一套代码覆盖手机、折叠屏、平板、手表及各类异形屏幕。

当前版本：**1.5.1**（`versionCode=15`），代码按 `core` 与 `feature` 分层拆分为 12 个 Gradle 模块；以 **GPL-3.0-only** 开源，并依据欧盟 GDPR / ePrivacy 实现明示同意与数据主体权利交互。

![轻舟浏览器多端界面预览](docs/ui-preview.png)

> 上图是根据实际布局资源绘制的**界面示意图**，用于展示四套自适应布局的结构与视觉语言，并非真机截图。实际界面以设备渲染为准。

---

## 为什么是“轻舟”

- **原生且模块化**：全部使用 Kotlin 与标准 Android View 体系，不依赖 Compose 或跨端框架；核心纯逻辑、数据、隐私同意、更新、设计系统、导航契约与功能界面分别落在独立模块，边界清晰、可单独测试；`feature` 之间无横向依赖。
- **功能齐全**：多标签、地址栏智能解析与联想、本地起始页、书签、历史、下载管理、页内查找、网页分享、桌面模式、无图模式、浅/深色主题、无痕浏览、阅读器模式、稍后阅读、追踪拦截、打印/PDF、字体缩放、键盘快捷键与资料库 JSON 备份。
- **自己会适应**：`DeviceProfile` 纯规则引擎 + 多维度资源限定符（宽度、高度、方形、圆屏、超宽、极矮、极小），覆盖手机、折叠屏、平板、手表、方形屏、车机/电视窗口与分屏，并钳制字体缩放与触控目标，避免重叠、截断与零高度视口。
- **流畅而克制**：统一动画层提供面板滑入、标签交叉淡入、列表交错入场与轻按反馈，尊重用户动画开关与系统动画缩放；不使用第三方统计 SDK，不申请定位/相机/麦克风，不允许网页访问本地文件，不绕过 SSL 错误。
- **更新链路可靠**：官网镜像、GitHub Releases API 与 Atom 四路并发竞速、首个可用结果即返回（点击后即时弹出玻璃状态窗，60 秒内复用结果）；应用内下载 0ms 弹出进度窗，校验 SHA-256、ZIP 完整性、包名与同签名证书；同一版本安装包校验通过后再次点击直接安装，不重复下载。

---

## 功能特性

### 浏览内核

| 模块 | 说明 |
| --- | --- |
| 渲染内核 | 系统 `android.webkit.WebView`，随系统 WebView 更新；`WebViewConfigurator` 集中配置安全与偏好 |
| 多标签 | 最多 12 个标签；底部弹层支持切换、关闭、新建、搜索标签、「关闭其他」与「全部关闭」；标签列表与当前索引持久化 |
| 地址栏 | 纯 URL / 裸域名 / `localhost` / IP 自动补全协议；其余输入转为搜索；实时联想书签、历史与搜索建议；点击左侧图标查看站点安全信息；支持粘贴并打开 |
| 导航 | 1.4.0 统一胶囊顶栏（后退、前进、地址、收藏、主题、更多）与底部 4 项胶囊 TabBar（起始页、隐私、标签、设置）；刷新、下拉刷新；长按前进/后退弹出当前标签导航历史；带加载进度条与 favicon；桌面/平板支持键盘快捷键 |
| 起始页 | 内置 `about:home` 本地页面：无 JavaScript、带 CSP、实时问候语与大时钟、玻璃搜索胶囊、常访站点四宫格（含阅读器入口）、「今日一览」隐私卡片、隐私报告、稍后阅读与最近书签，浅色/深色自适应 |
| 页内查找 | `WebView.findAllAsync`，上一个/下一个、匹配计数与关键词高亮；顶部查找栏从上方平滑滑入 |
| 分享与外链 | 系统分享面板分享当前链接；用外部浏览器打开当前页面（可配置） |
| 网页下载 | 应用内 `DownloadEngine`：HTTPS 断点续传、自动重试、暂停/继续/取消、重复 URL 复用、完成通知与打开/分享；保存到应用私有下载目录，无需存储权限，资料页展示进度、大小与时间 |
| 阅读器 | 提取正文并剥离脚本、样式、表单与外链，重新转义输出为无脚本 CSP 阅读视图；支持独立于全局缩放的阅读器字号 |
| 打印 | 调用系统 `PrintManager` 与 `WebView.createPrintDocumentAdapter` 打印或存为 PDF |
| 上传与弹窗 | `WebChromeClient.onShowFileChooser` + `ActivityResultLauncher`；支持用户手势触发的 `target="_blank"` 与 `window.open` |

### 内容与数据

| 模块 | 说明 |
| --- | --- |
| 书签 | SQLite 持久化、标题与 URL 去重、可重命名/修改 URL、一键收藏/取消 |
| 历史 | SQLite UPSERT 记录访问次数，保留最近 1000 条，支持逐条删除、搜索与清空 |
| 稍后阅读 | SQLite `reading_list` 表，菜单一键加入，资料页第四 Tab「稍后阅读」管理 |
| 下载记录 | 本地 SQLite `downloads` 表持久化任务状态、路径、字节数与 MIME，进程重启后可恢复；「下载」页点击可暂停、继续、重试或打开文件 |
| 数据备份 | 将书签、历史与阅读列表导出为本地 JSON，并可从轻舟导出的 JSON 恢复；解析时校验格式、URL 协议与条目数量 |
| 设置 | 搜索引擎（必应 / 百度 / Google / DuckDuckGo）、外观主题（跟随系统 / 浅色 / 深色）、保存历史、阻止第三方 Cookie、桌面模式、页面缩放、无图模式、安全浏览、界面动画开关、启动自动检查更新 |
| 数据清理 | 一键清除 Cookie、WebStorage、表单数据、HTTP 认证、缓存、历史与标签缓存；菜单可清除当前站点数据 |
| 隐私统计 | 本地统计最常拦截的追踪域名与拦截次数，仅保存域名与计数，不上传 |
| 欧盟合规交互 | 首次启动明示同意闸门（`ConsentActivity`）：网站存储、浏览历史、自动更新检查、通知权限四项默认全部关闭；可随时逐项撤回，撤回与同意同样简单；`LegalActivity` 内置 GDPR Art. 13 隐私声明与完整 GPL-3.0 文本；支持结构化 JSON 导出个人数据与一键删除全部个人数据 |

### 自动更新（1.3.2 强化）

- **多通道容错检查**：依次尝试 GitHub Releases `latest` API → Releases 列表 API → 公开 `releases.atom` 订阅源 + tag 详情；当 API 被限流或不可达时，Atom 通道可直接由稳定标签构造本项目公开资产地址并用 `HEAD` 确认存在，避免单一通道故障阻断更新。
- **Linux 内核风格版本号**：`v<主版本>.<次版本>[.<补丁>]`，补丁位为 0 时省略（如 `v1.0`、`v1.1`、`v1.3.2`）；候选版本 `v1.2-rc1` 等永不会触发更新提示；草稿与预发布同样跳过。
- **应用内下载窗口**：更新包与网页下载均不再依赖系统 `DownloadManager`，由 `UpdateDownloader` / `DownloadEngine` 直接通过 HTTPS 下载并弹出液态玻璃实时进度窗口，支持断点续传、取消、网络波动自动重试与失败一键重试。
- **三重完整性校验**：Release `.sha256` 附件或说明中的 SHA-256 比对 + APK 全条目 ZIP CRC 校验 + 包名与同签名证书校验。损坏或不匹配的文件自动删除并可重试；哈希来源冲突时保守降级为 ZIP CRC + 签名校验，不阻断正版更新。
- **幂等更新状态机**：同一版本已校验通过的缓存 APK 再次点击**直接安装**，绝不重复下载；下载中重复点击复用同一个进度窗口；状态持久化，进程重启后可恢复待安装状态，被强杀的半成品状态会被安全清理。
- **安装权限引导**：缺少“安装未知应用”权限时打开系统设置，返回后自动继续安装；经 `FileProvider` 拉起系统安装器。
- **严格信任边界**：APK 与 `.sha256` 仅接受 `https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/<tag>/qingzhou-browser-<tag>.apk` 形式的本项目 Release 资产，拒绝查询参数、路径穿越、外部域名与明文 HTTP。

### 1.5.1 安全加固与体验修复

| 类别 | 变更内容 |
| --- | --- |
| 安全加固 | 移除 HTTPS 失败后的自动明文降级与主机降级记忆；新增网络配置将 GitHub 与官网镜像固定为 HTTPS；下载重定向禁止 HTTPS→HTTP；恢复待安装更新与拉起安装器前均复核已保存的 SHA-256；APK 校验增加 ZIP 条目数、单文件大小与解压总量上限；更新并发探测异常兜底；`qingzhou://` 内部动作仅允许由本地起始页触发 |
| 逻辑与健壮性 | 底部胶囊导航不再在每次返回时强制重置为起始页；GDPR 个人资料导出写入真实版本号；下载目录兜底路径与 FileProvider 白名单对齐；标签面板关闭回调去重并缓存搜索过滤结果 |
| 界面一致性 | 更新提示与下载进度弹窗统一近不透明玻璃并支持限高滚动；弹窗按钮等宽排布；胶囊导航绘制与点击热区扣齐内边距 |
| 可验证性 | 新增 4 条回归测试（下载重定向、更新主机白名单、弹窗限高、清单网络规则），总计 18 套件 / 116 单测通过 |

### 1.5.0 交互修复、标签页重做与视觉统一

| 类别 | 变更内容 |
| --- | --- |
| 起始页链接修复 | 起始页发起的 HTTP(S) 导航由 `TabWebViewClient` 显式接管，解决「常访站点与页面链接点不动、地址栏变化却仍停留在起始页」的问题；`setSupportMultipleWindows(false)` 让 `_blank` 链接在当前标签正常打开；网页标题不再被强制显示为「主页」 |
| 标签页重做 | 自绘 `TabsSheet` 替代 Material `BottomSheetDialog` 叠玻璃卡片，彻底消除工具栏与标签卡片重叠、搜索与批量操作不可用；补齐新建标签、新建无痕标签、关闭其他、关闭全部、搜索过滤、切换与长按菜单，列表高度按屏幕限高 |
| 视觉协调 | 起始页 CSS 8 位 hex 改为 `rgba()`，修复部分 WebView 将 `#40FFFFFF` 误解析为亮青色描边的问题；起始页、WebView 与窗口统一为同一蓝调渐变，消除顶栏下方硬边；顶栏图标按钮默认扁平无圆形底；底部 TabBar 选中态改为柔和中性高亮与高对比前景；弹窗玻璃提至近不透明，消除透底与重影 |
| 以人为本与合规 | 隐私报告、关于页、标签操作等文案改为自然易懂的中文；保留 GDPR / ePrivacy 明示同意、默认全关、撤回、Art.13 声明、JSON 导出与一键删除 |

### 1.4.2 iOS 玻璃质感统一与弹窗修复

| 类别 | 变更内容 |
| --- | --- |
| 玻璃材质重做 | `GlassPainter` 去掉内暗描边与厚重双层边，改为 1dp 极细半透明白边、柔和蓝调磨砂填充；新增 `TONE_SUBTLE` 无描边层，减少圆形嵌套；浅/深色窗口背景改为柔和蓝调渐变 |
| 单层胶囊 | 顶栏地址区与返回按钮收敛为单层玻璃胶囊，底部 `GlassCapsuleTabBar` 选中态改为图标圆形柔和高亮，徽章收进胶囊内不再压住图标；平板与手机布局同步 |
| 弹窗统一 | 新增自绘 `GlassDialog`（极细白边玻璃卡片、清晰标题/正文层级、分隔线按钮、小屏限高滚动），替换设置页、浏览器、资料库与手表地址栏共 17 处标准对话框，系统字体保持不变 |
| 功能与 bug 修复 | 保留全部菜单、设置、隐私同意、更新与资料库功能；修复二级页返回圆形按钮溢出胶囊、TabBar 徽章越界、编辑书签取消不关闭弹窗、手表地址弹窗仍用标准控件、小屏长列表溢出等问题；`GlassCapsuleTabBar` 高亮画笔复用，减少逐帧分配 |

### 1.4.1 更新提速、新功能与稳定性修复

| 类别 | 变更内容 |
| --- | --- |
| 更新检查不再久等 | `UpdateChecker` 改为官网 `releases/latest.json` 镜像、GitHub `latest` API、Releases 列表 API 与 Atom 四路并发竞速，2.5s 连接 / 4.5s 读取上限、总窗口 6s、首个可用结果立即返回；60 秒内存缓存避免重复等待；支持取消检查 |
| 即时界面反馈 | 新增 `UpdateCheckDialog` 与统一 `UpdateUi`：点击「检查更新」立刻弹出玻璃状态窗，结果到达后替换为更新详情（含 SHA-256）或动态岛提示；手机与设置页共用同一入口 |
| 更新下载即刻弹窗 | `UpdateController` 点击更新后 0ms 弹出准备进度窗，SHA-256 解析、缓存复用与完整性校验全部移到后台；下载阶段复用同一窗口并传入已解析校验值，避免重复网络往返；错误提示统一为动态岛胶囊 |
| 新功能 | 更多菜单新增「网页截图分享」（当前页 PNG 通过 FileProvider 分享）与「下载管理」；长按底部胶囊 TabBar 弹出快捷操作（新建标签、无痕标签、关闭全部标签、下载管理、检查更新、稍后阅读） |
| 稳定性修复 | 修复检查更新串行超时叠加、重复拉取 `.sha256`、取消下载后准备线程仍可能弹窗、更新安装提示使用系统 Toast 等问题；短超时与 daemon 探测线程避免后台任务堆积 |
| UI 显示修复 | 底部胶囊与分段控件选中态改为柔和着色玻璃 + 高对比蓝字（浅/深色对比度均 ≥ 4.5）；主题切换按钮随深浅色显示太阳/月亮图标；资料库、标签弹窗与手表资料库遗留标准背景统一为自绘玻璃胶囊；更新详情与失败弹窗改为自绘玻璃窗，SHA-256 分段折行不溢出 |

### 1.4.0 统一胶囊界面与起始页精修

| 类别 | 变更内容 |
| --- | --- |
| 一处胶囊、全端一致 | 新增自绘 `GlassCapsuleTabBar`（连续曲率玻璃胶囊 + 滑动选中胶囊 + 图标/文字双行 + 自绘标签数徽章），将旧 5 枚独立圆形底部按钮收敛为「起始页 / 隐私 / 标签 / 设置」4 项；顶栏收敛为单一漂浮玻璃胶囊，涵盖后退、前进、地址、收藏、主题与更多；设置、资料库、同意与法律页的 `GlassToolbar` 同步改为漂浮胶囊 |
| 起始页对齐官网预览 | 新的 `about:home` 采用深蓝径向渐变背景、问候语与实时大时钟、玻璃搜索胶囊、常访站点四宫格（Apple / GitHub / Wikipedia / 阅读器）、「今日一览」隐私卡片；保留无脚本 CSP、隐私报告、稍后阅读与最近书签；新增 `qingzhou://reader` 内部路由 |
| 新增功能 | 顶栏一键浅色/深色主题切换（与设置页偏好同步）；更多菜单补充后退/前进/主题入口（功能入口一项不少）；隐私报告新增本机追踪域名明细一键清除 |
| 全设备适配 | 手机、平板（sw600dp / sw900dp 侧栏与导航轨）、手表统一胶囊材质与透明背景；`AdaptiveWindow` 直接作用于胶囊 TabBar 高度，避免旧底栏高度被覆盖 |
| 回归检验 | 新增 `UnifiedCapsuleUiTest`：验证 1.4.0 胶囊顶栏与 4 项底栏、起始页时钟/常访/今日一览/深色背景与 CSP、二级页面漂浮胶囊绘制；Lint 0 Error |

### 1.3.9 Apple 视觉精修与深色模式全覆盖

| 类别 | 变更内容 |
| --- | --- |
| 深色模式全覆盖 | 修复 `AdaptiveWindow.apply` 从未真正启用 edge-to-edge 与主题化系统栏的问题：状态栏/导航栏透明、图标随昼夜自动切换为深色/浅色，并支持主题切换即时刷新；修复 `AdaptiveWindow` 重复调用导致系统栏 inset 累加的 bug |
| 深色资源冲突 | 删除与 `values/`、`values-night/` 冲突的冗余根目录 `res/colors.xml`，统一为 Apple iOS 18/26 标准系统色板；窗口背景改为 Apple 中性深浅渐变（`#F5F5F7→#E9E9EE` / `#000000→#121214`），无痕横幅与胶囊改为主题色 |
| 深色图标覆盖 | `GlassIconButton` 与 `GlassButton` 在未显式指定 tint 时默认按主题前景色着色，修复 22 个单色图标在深色模式下保持黑色、几乎不可见的遗漏；`GlassTabBar` 选中文字改为随滑块平滑过渡 |
| 起始页深色 | 移除「稍后阅读」内联浅蓝背景，改为随昼夜切换的 `--reading-bg` / `--reading-fg` 变量，并为表单控件声明 `color-scheme` |
| Apple 视觉精修 | `GlassPainter` 改为 Apple 连续曲率圆角（每角两段三次贝塞尔）与更精确的深色液态玻璃材质，修复 `TONE_PROMINENT` 冗余三元；设置页实现 iOS 大标题随滚动折叠进导航栏；全应用 75 处系统 Toast 替换为自绘「动态岛」玻璃胶囊通知，深浅色均完整覆盖 |
| 回归检验 | 新增 `DarkModeRegressionTest`：验证 Apple 深色色板、edge-to-edge 与 inset 幂等、深色图标着色、动态岛胶囊绘制；扩展 `HomePageTest` 断言深色无浅色内联样式；全部单测与 Lint 通过 |

### 1.3.8 最终版：GPL-3.0 开源与欧盟 GDPR / ePrivacy 合规

| 类别 | 变更内容 |
| --- | --- |
| 开源许可 | 新增官方 GNU GPL-3.0 全文 `LICENSE`（674 行）并打包为 `app/src/main/assets/LICENSE-GPL-3.0.txt`；全部 75 个 Kotlin 与 85 个 XML 源文件加注 `SPDX-License-Identifier: GPL-3.0-only`；设置页提供「开源许可与源代码」入口，满足 GPLv3 §5/§6 的许可展示与对应源码提供义务 |
| 明示同意闸门 | 新增 `core:privacy` 与 `feature:consent` 模块。`ConsentPolicy` 为纯函数隐私规则，四项可选处理（网站存储、浏览历史、自动更新检查、通知）默认全部关闭；首次启动在完成选择前不创建 WebView、不写 Cookie/DOM Storage、不发起自动更新请求、不申请系统通知权限；返回键等同于「仅允许必要」，拒绝与同意同样容易 |
| 法律依据披露 | `PrivacyNotice` 按 GDPR Art. 13/14 与 ePrivacy Art. 5(3) 列出控制者、处理目的与合法基础、数据类别、保留期限、第三方接收方与跨境传输、数据主体权利、儿童保护与监管投诉渠道；应用内可随时查看 |
| 数据主体权利 | 设置页新增「管理同意 / 撤回同意」「隐私声明与法律依据」「导出我的个人数据」「删除全部个人数据」；导出包含书签、历史、阅读列表、下载记录与同意记录的结构化 JSON（Art. 15/20）；删除涵盖 SQLite、下载文件、更新缓存、Cookie、WebStorage、表单与同意记录（Art. 17） |
| 同意门控生效边界 | `Prefs` 在读取边界以有效同意校验历史与更新开关，旧版本遗留的偏好值未经重新同意不会继续生效；`WebViewConfigurator` 在未同意网站存储时禁用 Cookie / DOM Storage / 表单数据库并强制拦截第三方 Cookie；撤回同意即时清空 Cookie 与 WebStorage 并刷新页面 |
| 已修复模块 bug | 修复 `LibraryActivity` 从后台返回后未重新注册下载监听导致的进度不刷新；`DownloadEngine` 暂停/取消与异常竞态误标失败、重定向未校验目标白名单；`DownloadRules.canResume` 未校验 Content-Range 总长度；`UpdateDownloader` 取消标志被入口重置、重定向未校验 GitHub 官方主机；`UpdateChecker` 与 `UpdateDownloader` 增加重定向主机校验；`UpdateController` 取消标志竞态；`SettingsActivity` 受同意门控的开关与真实状态同步 |
| 回归检验 | `UiLayoutRegressionTest` 扩展至手机/平板/手表 20 次布局检验（14 套布局）并新增「同意页全部开关默认关闭」断言与绘制冒烟；新增 `ConsentPolicyTest` 覆盖同意有效性、隐私默认、逐项撤回与第三方 Cookie 门控 |

### 1.3.7 界面显示修复与稳定性增强

| 类别 | 修复内容 |
| --- | --- |
| 大面积空白根因 | `GlassSwitch` 继承裸 `View` 且未覆写 `onMeasure`，`wrap_content` 时测得整行宽度、高度 0，挤占同排文字容器，导致设置页含开关的分组整片空白；现为全部自绘控件补齐固有尺寸测量（`GlassSwitch` 52×32dp、`GlassIconButton` 44×44dp、`GlassButton` 按文字/图标自适应、`GlassProgress` 与 `GlassTabBar` 明确高宽） |
| 工具栏空按钮 | `GlassToolbar` 默认提供返回箭头并按当前主题自动着色，修复设置/资料库等页面左上角圆形按钮无图标的问题 |
| 玻璃质感 | `GlassPainter` 内层描边补齐 `STROKE` 样式，修复原先误以半透明填充覆盖卡片内部导致的发灰、发白 |
| 更新稳定性 | `UpdateController` 为下载准备与下载线程增加兜底异常捕获，任何非预期异常均复位状态、关闭进度弹窗并给出重试入口，避免更新卡死 |
| 下载一致性 | `DownloadEngine` 入队时即按 URL 推断文件名，且下载过程中不再单方面改写显示名，保证数据库文件名与磁盘路径一致 |
| 布局回归检验 | 新增 `UiLayoutRegressionTest`，在手机、平板、手表尺寸下 inflate 16 套布局，断言 Glass 控件不塌缩、开关不吞并标签列，并执行完整绘制冒烟 |

### 1.3.6 液态玻璃 UI、通用下载与全设备适配

| 能力 | 说明 |
| --- | --- |
| 本地自绘液态玻璃 | `GlassPainter` 以 Canvas 绘制多层半透明折射、顶部高光、底部反射、双层描边与随按压移动的镜面光斑；实现 `GlassIconButton`、`GlassButton`、`GlassSwitch`、`GlassProgress`、`GlassCard`、`GlassToolbar`、`GlassTabBar`、`GlassInputBar`，替换全部 Material 按钮、开关、工具栏、卡片、标签栏与系统进度条 |
| 深浅色玻璃色板 | 新增缺失的 `values-night/colors.xml` 与夜间渐变画布，修复深色模式自定义颜色不切换的问题；移除 Material 动态取色以统一 iOS 色板 |
| 应用内通用下载 | 新增 `core:download` 模块：`DownloadEngine` + SQLite `DownloadStore` + `DownloadRules` 纯安全规则，支持断点续传、有界重试、暂停/继续/取消/重试、同 URL 任务复用、Content-Disposition 文件名解析、路径穿越防护、完成通知与 FileProvider 打开/分享 |
| 异形设备适配 | `DeviceProfile` / `AdaptiveWindow` 运行时计算窗口尺寸、圆屏安全区、字体缩放钳制、超宽内容居中、矮屏压缩；新增 `values-sw240dp`、`values-sw1200dp`、`values-h360dp`、`values-h480dp`、`values-w840dp`、`values-round` 等限定符 |
| 交互与显示修复 | 自绘按钮改为抬起触发并支持长按；修复玻璃标签栏选中文字对比度、进度弹窗窄屏宽度、分段控件滑动动画与开关弹簧回弹 |

### 1.3.0 Kotlin 多模块与体验增强

| 功能 | 说明 |
| --- | --- |
| Kotlin 重写 | 44 个 Kotlin 源文件、0 个 Java 源文件；保留原有包名、偏好键、SQLite 表结构与标签 JSON 格式，可从 1.2.1 平滑升级 |
| 分层解耦 | `core:navigation` 定义 `FeatureIntentProvider` / `Navigator`，功能模块只依赖契约，不横向依赖 |
| 统一动画层 | `MotionUtils` 提供横向/纵向面板滑入、交叉淡入、列表交错入场、弹簧按反馈与进度条动画；支持动画开关与系统动画缩放 |
| 键盘快捷键 | 桌面/平板支持新建标签、关闭标签、聚焦地址栏、页内查找、刷新、后退/前进与关闭查找栏 |
| 标签搜索 | 标签弹层输入关键词实时过滤标签 |
| 阅读器字号 | 阅读器独立字号 0.75–1.5 倍，不影响全局网页缩放 |
| 资料库备份 | 书签、历史与阅读列表 JSON 导出/导入 |
| 站点数据清理 | 按当前站点清除 Cookie 与 WebStorage 后重载 |
| 下载增强 | 下载项复制链接与重新下载 |

### 1.2.0 iOS 风格视觉与隐私能力

| 功能 | 说明 |
| --- | --- |
| iOS 视觉系统 | Apple 系统色（`#007AFF` / `#0A84FF`）、胶囊地址栏、大标题、圆角分组卡片、细分隔线、半透明工具栏；深浅色自适应 |
| 无痕浏览 | 独立标签集，不写历史、不保存 Cookie/表单数据，退出时自动清理并恢复常规标签；无痕期间禁止收藏与保存阅读列表 |
| 追踪拦截与隐私报告 | `shouldInterceptRequest` 拦截常见广告/统计域名，统计拦截次数与 HTTPS 升级次数；起始页与设置页可查看 |
| HTTPS 优先 | 主框架明文 HTTP 导航自动尝试升级 HTTPS，失败后自动回退并记忆该主机，避免循环 |
| 网页字体缩放 | 50%–200%（25% 步进），主菜单与设置页均可调整，作用于所有标签 |
| 长按链接/图片 | 新标签打开、复制链接、分享、下载链接、复制图片地址 |
| 桌面快捷方式 | 长按应用图标可新建标签、打开书签/历史、进入设置 |

### 多端自适应

`DeviceProfileEngine` 以窗口 `widthDp / heightDp / smallestWidthDp / fontScale / isRound` 计算设备类别与布局模式，所有输出均钳制到安全范围，确保任意尺寸下网页视口高度大于 0、触控目标不小于 34dp、字号不溢出。

| 设备类别 | 判定条件示例 | 布局策略 |
| --- | --- | --- |
| `WATCH` | 圆屏 / `sw < 240dp` | 极简 4 键底栏、圆屏安全边距、隐藏地址栏 |
| `ULTRA_COMPACT` | `sw < 320dp` 或边长 `< 300dp` | 单列紧凑模式，压缩顶栏与底栏 |
| `SQUARE` | 宽高比 0.85–1.18 | 方形屏按宽度自动切换单列或导航轨 |
| `ULTRA_SHORT` | 高度 `<= 430dp` 且宽度 `>= 600dp` | 横屏矮窗口隐藏底栏、改用左侧导航轨 |
| `FOLDABLE_COVER` | 折叠外屏 `680–900dp` | 左侧导航轨，避免底栏遮挡网页 |
| `COMPACT_PHONE` / `PHONE` | 常规手机与超长全面屏 | 底部 5 键导航、胶囊地址栏 |
| `TABLET` | `sw >= 600dp` 或宽屏 `>= 840dp` | 左侧导航轨 + 可收起侧栏 |
| `DESKTOP_WIDE` | `sw >= 900dp` 或宽度 `>= 1500dp` | 导航轨 + 侧栏 + 内容居中宽度上限 |

资源层面叠加 `layout/`、`layout-sw600dp/`、`layout-sw900dp/`、`*_watch.xml` 与 `values-sw240dp`、`values-sw600dp`、`values-sw900dp`、`values-sw1200dp`、`values-h360dp`、`values-h480dp`、`values-w840dp`、`values-round`、`values-night` 限定符。

补充说明：
- 窗口通过 `WindowCompat.setDecorFitsSystemWindows(false)` + `WindowInsetsCompat` 处理，适配刘海/挖孔屏、手势导航与圆屏安全区，状态栏图标随深浅色切换。
- 使用 Material 3 DayNight 作为主题属性载体，但可见控件全部为自绘液态玻璃视图；支持“跟随系统 / 浅色 / 深色”切换，窗口背景为 iOS 风格渐变画布。
- 最小文字字号 11sp；所有玻璃控件遵守用户动画开关与系统动画时长缩放。

### 安全与隐私

- 默认禁用 `setAllowFileAccess(false)` 与 `setAllowContentAccess(false)`，网页无法读取本地文件。
- 混合内容策略为 `MIXED_CONTENT_NEVER_ALLOW`，降级 HTTP 资源直接阻止。
- 开启 Safe Browsing（可于设置关闭）；SSL 证书错误时一律 `handler.cancel()`，不提供“继续访问”。
- 严格外部协议白名单：仅 `tel`、`mailto`、`sms`、`geo` 允许交给系统应用；`file:`、`content:`、`intent:`、`javascript:` 及未知协议一律拦截并提示，杜绝 `intent:` 绕过。
- 内置广告/统计域名规则，在 `shouldInterceptRequest` 中拦截子资源请求；开启 HTTPS 优先时对公网 HTTP 主框架导航自动升级，失败后回退并记忆该主机；`hostOf` 截断查询与片段，防止追踪域名绕过，同时识别仿本地域名（如 `127.evil.com`）。
- 无痕浏览期间禁用 Cookie 与持久化标签，退出时清除 Cookie、WebStorage 与表单数据；不记录历史，也不允许保存书签或阅读列表。
- 网页权限请求（摄像头/麦克风等）与定位请求一律拒绝；文件选择必须由用户主动触发。
- 渲染进程异常退出时（`onRenderProcessGone`）自动回收并重建标签，避免整个浏览器崩溃。
- 不包含统计、广告、推送 SDK；不采集、不上传任何用户数据。
- 本地起始页与阅读器视图均为静态 HTML，不含脚本并带严格 CSP。

---

## 技术栈

| 项 | 取值 |
| --- | --- |
| 语言 | Kotlin 2.0.21（JVM 目标 Java 17） |
| 最低系统 | Android 8.0（API 26） |
| 目标 / 编译 SDK | API 35 |
| UI | XML View + 本地自绘 `core:design` 液态玻璃控件 + AppCompat 1.7.0 + RecyclerView 1.3.2 + DynamicAnimation |
| WebView 扩展 | androidx.webkit 1.12.1 |
| 持久化 | `SharedPreferences` + `SQLiteOpenHelper`（书签/历史/阅读列表/下载任务） |
| 应用内更新 | `HttpURLConnection` + `UpdatePolicy` 状态机 + `FileProvider` |
| 构建 | Gradle Wrapper 8.9 + Android Gradle Plugin 8.7.3 |
| 测试 | JUnit 4.13.2（纯 JVM 单元测试） |

---

## 工程结构

```text
qingzhou-browser/
├── app/                                     # 应用壳：主题、跨模块导航契约注册
│   └── src/main/java/com/siyang/qingzhou/QingzhouApp.kt
├── core/
│   ├── common/                              # 纯 JVM 可测逻辑与数据模型
│   │   ├── UrlUtils.kt                      # URL 规范化、显示、host 解析、文件名清洗
│   │   ├── UrlSafety.kt                     # 外链白名单、追踪域名规则、HTTPS 升级、本地主机判断
│   │   ├── SearchEngine.kt                  # 搜索引擎枚举与查询编码
│   │   ├── TabStore.kt                      # 标签 JSON 序列化与容错恢复（上限 12）
│   │   ├── HomePage.kt                      # 无脚本 CSP 起始页 HTML
│   │   ├── ReaderMode.kt                    # 无脚本正文提取与阅读器字号
│   │   ├── LibraryBackup.kt                 # 资料库 JSON 备份解析与生成
│   │   ├── KeyboardShortcuts.kt             # 桌面/平板快捷键映射
│   │   ├── PrivacyStats.kt                  # 本地追踪域名统计
│   │   ├── DeviceProfile.kt                 # 极端设备分类与安全布局参数纯规则
│   │   └── model/                           # Bookmark / HistoryItem / LibraryItem
│   ├── data/                                # 本地持久化
│   │   ├── Prefs.kt                         # SharedPreferences 与更新状态持久化
│   │   ├── BrowserDatabase.kt               # bookmarks / history / reading_list SQLite
│   │   └── LibraryBackupIO.kt               # 资料库备份文件读写
│   ├── design/                              # 液态玻璃设计系统、主题、动画与适配
│   │   ├── GlassPainter.kt                  # 液态玻璃 Canvas 绘制核心
│   │   ├── GlassIconButton.kt / GlassButton.kt / GlassSwitch.kt
│   │   ├── GlassProgress.kt / GlassCard.kt / GlassToolbar.kt
│   │   ├── GlassTabBar.kt / GlassInputBar.kt
│   │   ├── AdaptiveWindow.kt                # 运行时窗口适配、Insets 与圆屏安全区
│   │   ├── UiUtils.kt                       # Edge-to-Edge、主题模式、手表判断、格式化
│   │   ├── MotionUtils.kt                   # 统一动画层
│   │   └── src/main/res/                    # attrs / drawable / 13 组 values 限定符 / file_paths.xml
│   ├── download/                            # 应用内通用下载引擎
│   │   ├── DownloadEngine.kt                # HTTPS 下载、断点续传、重试、暂停/取消、URL 复用
│   │   ├── DownloadStore.kt                 # SQLite 下载任务持久化
│   │   ├── DownloadRules.kt                 # URL 白名单、文件名清洗、Content-Disposition、Range 判定
│   │   ├── DownloadTask.kt                  # 任务模型与状态
│   │   └── DownloadNotifications.kt         # 进度/完成/失败通知与打开/分享 Intent
│   ├── navigation/                          # 功能模块导航契约
│   │   └── NavContracts.kt                  # NavContracts / FeatureIntentProvider / Navigator
│   └── update/                              # 应用内更新链路
│       ├── UpdateChecker.kt                 # 多通道更新检查与版本比较
│       ├── UpdateInfo.kt                    # 更新信息模型
│       ├── UpdatePolicy.kt                  # 哈希、清单、缓存复用与退避纯规则
│       ├── UpdateDownloader.kt              # HTTPS 下载、断点续传、完整性与签名校验
│       ├── UpdateController.kt              # 幂等更新状态机与进度窗口协调
│       ├── UpdateProgressDialog.kt          # 应用内进度弹窗
│       ├── UpdateInstaller.kt               # 安装权限引导与 FileProvider 安装
│       └── ApkSignature.kt                  # v2/v3 签名证书一致性校验
├── feature/
│   ├── browser/                             # 主浏览器界面
│   │   ├── MainActivity.kt                  # 标签、地址栏、WebView、查找、下载、侧栏、菜单
│   │   ├── BrowserTab.kt                    # 标签模型与页面错误模型
│   │   ├── WebViewConfigurator.kt           # WebView 安全设置与偏好应用
│   │   ├── TabsSheet.kt                     # 标签弹层与搜索
│   │   ├── PullToRefresh.kt                 # 平滑下拉刷新指示器
│   │   └── ShortcutHelper.kt                # 桌面长按快捷方式
│   ├── library/                             # 书签 / 历史 / 下载 / 稍后阅读
│   │   ├── LibraryActivity.kt
│   │   └── LibraryAdapter.kt
│   └── settings/                            # 设置、隐私报告与数据备份
│       └── SettingsActivity.kt
├── docs/ui-preview.png
├── gradle/wrapper/                          # Gradle 8.9 Wrapper
├── build.gradle
├── settings.gradle
└── gradle.properties                        # qzVersionName / qzVersionCode 版本真源
```

---

## 构建与运行

### 环境要求

- JDK 17 及以上
- Android SDK Platform 35 与 Build-Tools 35.0.0
- 通过 Android Studio 打开工程，或配置 `ANDROID_HOME` 后用命令行构建
- 首次构建需要联网下载 Gradle 8.9、AGP、Kotlin 与 AndroidX 依赖；`settings.gradle` 已配置腾讯 Maven 镜像并保留 `google()` / `mavenCentral()` / `gradlePluginPortal()`，可按所在网络环境调整

### 命令行构建

```bash
# 1. 调试包
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 2. 全量单元测试
./gradlew test
# 报告：各模块 build/reports/tests/testDebugUnitTest/index.html

# 3. Lint 静态检查
./gradlew lint
# 报告：各模块 build/reports/lint-results-debug.html

# 4. 全量验证 + 正式签名发布包
./gradlew test lint assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

安装到已连接的设备或模拟器：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
# 或安装正式签名版
adb install -r app/build/outputs/apk/release/app-release.apk
```

> **发布签名说明**：正式签名密钥不写入仓库（`.gitignore` 忽略 `*.jks` / `local.properties`）。在本机 `local.properties` 中配置以下四项即可生成 `si-yang-me` 签名的 release 包，也可用对应的 `QZ_*` 环境变量：
>
> ```properties
> qz.keystore.path=/path/to/qingzhou-browser-release.jks
> qz.keystore.password=...
> qz.key.alias=si-yang-me
> qz.key.password=...
> ```
>
> 启用 APK Signature Scheme v2 / v3。密钥请**务必长期备份**：Android 仅允许同一签名证书的版本覆盖安装，丢失密钥将导致后续无法推送更新。未配置上述属性时 `assembleRelease` 仍可构建，但产物为未签名包。

### 发布签名证书

正式发布包由 `si-yang-me` 密钥签名（RSA 4096，v2/v3），证书 SHA-256：

```text
d428c900bed1b7be825850678b2a3943ab9378eb7bca91b77df6994c698bae44
```

应用内更新会校验下载 APK 与当前应用证书一致，拒绝未签名、被篡改或其他证书签名的包。从早期 Debug 签名版升级到正式签名版需先卸载旧版一次；此后同证书版本可无缝自动更新。

---

## 测试与质量

本工程在交付前完成以下验证（全部通过）：

| 检查项 | 结果 |
| --- | --- |
| `test` | **18 个测试套件、116 条单元测试全部通过**，0 失败 / 0 错误 / 0 跳过 |
| `lint` | **0 Error** |
| `assembleRelease` | 构建成功，生成 `si-yang-me` 正式签名 APK（SHA-256 `2cba61faa917ddf6256ab21fe98d737061353c9b7352e1e8304363d8e22605e9`）；`apksigner verify --verbose` 通过 v2/v3 方案；包名 `com.siyang.qingzhou`，`versionName 1.5.1`（`versionCode 15`），签名证书指纹 `d428c900bed1b7be825850678b2a3943ab9378eb7bca91b77df6994c698bae44` |
| 更新链路实测 | 已实测 `latest` API、Releases 列表 API、公开 Atom Feed 与 Release APK 的 HEAD 可达性 |

单元测试覆盖：

- `core:common`：`UrlUtilsTest`、`UrlSafetyTest`、`SearchEngineTest`、`TabStoreTest`、`HomePageTest`、`ReaderModeTest`、`LibraryBackupTest`、`KeyboardShortcutsTest`、`PrivacyStatsTest`，覆盖 URL 规范化、协议白名单、追踪域名与本地主机判断、搜索引擎、标签序列化、无脚本 HTML 与转义、备份解析、快捷键与隐私统计。
- `core:download`：`DownloadRulesTest`，覆盖 URL 协议白名单、路径穿越清洗、RFC 5987 文件名解析、重名去重与 Range 续传判定。
- `core:common` 额外包含 `DeviceProfileTest`，覆盖手表、方形、超矮横屏、折叠屏、超宽桌面、超大字体与超长屏等极端窗口。
- `core:update`：`UpdateCheckerTest`、`UpdatePolicyTest`、`ApkSignatureTest`，覆盖 Linux 风格版本比较、草稿/预发布过滤、JSON 数组与 Atom 标签解析、API 限流时的公开资产构造、SHA-256 清单与冲突检测、缓存复用、退避策略、签名指纹与篡改检测。
- `core:privacy`：`ConsentPolicyTest`，覆盖缺失/过期同意、隐私默认、逐项撤回、第三方 Cookie 授权前置条件与个人数据导出格式。
- `app`：`UiLayoutRegressionTest` 覆盖 14 套布局在手机/平板/手表 20 次测量中的尺寸、标签列不被开关吞并、绘制冒烟与 GDPR 默认关闭断言；`DarkModeRegressionTest` 覆盖深色色板、edge-to-edge、inset 幂等、深色图标着色与动态岛胶囊；`UnifiedCapsuleUiTest` 覆盖 1.4.0 胶囊导航、起始页一致性、1.4.1 长按快捷回调、1.4.2 单层胶囊与自绘玻璃弹窗（含取消关闭与小屏滚动）、选中态对比度与自绘玻璃搜索栏；`UpdateCheckerTest` 覆盖 1.4.1 同源镜像 JSON 解析、不可信下载链接拦截与 SHA-256 折行。

**验证边界**：当前构建环境为无图形界面的 Linux 容器，未连接 Android 真机或模拟器，因此上述结果来自编译、JVM 单元测试、Android Lint 与 `apksigner` 校验，尚未进行真机交互与多设备界面实测。

---

## 已知限制

- 仅支持 `http` / `https` 网页；`file://` 与 `content://` 页面不对网页开放（出于安全考虑）。
- 未实现密码管理、多窗口分屏与桌面小组件；追踪拦截采用内置静态域名列表，不含规则订阅与自定义规则界面。
- 阅读器模式基于本地正文提取，对复杂动态页面可能无法生成阅读视图。
- 自动更新依赖 GitHub Releases 网络可达，且安装时需允许“安装未知应用”；若某次 Release 缺少 `.sha256` 附件，仍会以 ZIP CRC、包名与同签名证书校验，但无法进行 SHA-256 比对。
- 从 v1.0 / v1.2 等 **Debug 签名版**升级到 v1.2.1 及之后的 **正式签名版**时，Android 不允许跨签名覆盖安装，需先卸载旧版一次；此后同一 `si-yang-me` 密钥签名的版本可正常自动更新。
- 从 v1.3.2 及更早版本升级时，旧系统 `DownloadManager` 中的下载记录不会自动迁移到应用内下载表，但原文件仍保留在设备下载目录中；历史仅保留最近 1000 条；发布版未启用代码混淆。
- 手表界面以 Wear 独立应用方式声明（`com.google.android.wearable.standalone=true`），但仍使用完整 APK 内置的 WebView，实际体验取决于手表设备的 WebView 支持情况。
- 已发布的 Git 标签与 Release 附件保持不可变；`main` 分支可能包含标签之后的文档与源码补丁。

---

## 资料来源

- `gradle.properties:8-9`：版本真源 `qzVersionName=1.5.1`、`qzVersionCode=15`
- `core/design/src/main/java/com/siyang/qingzhou/core/design/GlassCapsuleTabBar.kt`：1.4.0 自绘胶囊底部导航与徽章
- `settings.gradle`：12 个 Gradle 模块清单
- `core/update/src/main/java/com/siyang/qingzhou/core/update/UpdateChecker.kt:23-190`：多通道更新检查、Atom 备用通道与资产信任规则
- `core/update/src/main/java/com/siyang/qingzhou/core/update/UpdateDownloader.kt:15-137`：应用内下载、断点续传与完整性校验
- `core/update/src/main/java/com/siyang/qingzhou/core/update/UpdateController.kt`：幂等更新状态机与异常兜底
- `app/src/test/java/com/siyang/qingzhou/UiLayoutRegressionTest.kt`：全设备布局尺寸与绘制回归检验
- `core/update/src/main/java/com/siyang/qingzhou/core/update/UpdatePolicy.kt:5-110`：纯函数策略
- `core/common/src/main/java/com/siyang/qingzhou/core/common/UrlSafety.kt`：外链白名单与追踪域名规则
- `core/design/src/main/java/com/siyang/qingzhou/core/design/MotionUtils.kt`：统一动画层
- `core/common/src/main/res/values/strings.xml:141`：应用关于文案与 Kotlin 多模块描述
- `app/build.gradle:27-30`、`core/design/src/main/res/xml/file_paths.xml`：版本配置与 FileProvider 路径

---

## 许可

本工程以 **GNU General Public License v3.0 only（GPL-3.0-only）** 发布。

- 完整许可证文本见根目录 [`LICENSE`](LICENSE)，并随 APK 打包于 `assets/LICENSE-GPL-3.0.txt`，应用内「设置 → 开源许可与源代码」可直接阅读。
- 对应源代码位于 <https://github.com/Si-Yang-ME/qingzhou-browser>；你可以自由运行、研究、修改与再分发，但再分发时必须保留相同许可证与版权/SPDX 声明、提供对应源码，并遵守 GPLv3 全部条款。
- 本程序按「原样」提供，不提供任何明示或默示担保；具体权利与义务以 `LICENSE` 全文为准。
