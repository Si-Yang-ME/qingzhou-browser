// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.privacy

/**
 * GDPR Art. 13/14 transparency notice and ePrivacy information, presented before any
 * optional processing starts and permanently available from Settings.
 */
object PrivacyNotice {

    const val SOURCE_REPOSITORY = "https://github.com/Si-Yang-ME/qingzhou-browser"
    const val CONTACT_URL = "https://github.com/Si-Yang-ME/qingzhou-browser/issues"
    const val LICENSE_NAME = "GNU General Public License v3.0 only (GPL-3.0-only)"

    val CONSENT_INTRO: String =
        "轻舟浏览器尊重你的隐私。依据欧盟《通用数据保护条例》（GDPR）与《电子隐私指令》（ePrivacy），" +
            "除维持浏览器基本运行所必需的本地设置外，任何可选数据处理都必须先获得你自由、具体、知情且明确的同意。" +
            "所有选项默认关闭，你可以随时在「设置 → 隐私与同意」中以同样简单的方式撤回。"

    val NOTICE_TEXT: String = """
轻舟浏览器隐私声明（GDPR Art. 13 / ePrivacy）

一、数据控制者与联系方式
本应用由开源维护者 Si-Yang-ME 以个人身份提供，无商业实体、无广告网络、无数据分析 SDK。
联系与行使权利渠道：https://github.com/Si-Yang-ME/qingzhou-browser/issues

二、处理目的、数据类别与法律依据
1. 必要本地设置与标签状态（始终启用）
   类别：主题、搜索引擎、窗口布局、标签页列表、同意记录。
   法律依据：GDPR Art. 6(1)(b)（提供用户请求的服务）与 Art. 6(1)(f)（合法利益）。
   仅保存在本机应用私有目录，不上传、不用于画像。

2. 网站存储（Cookie / DOM Storage / 表单数据库）
   类别：你主动访问的网站写入的 Cookie 与本地存储。
   法律依据：ePrivacy Art. 5(3) 与 GDPR Art. 6(1)(a) 明示同意。
   未同意时禁用 Cookie 与 DOM Storage，并默认拦截第三方 Cookie 与已知追踪域名。
   撤回同意会立即禁用存储并可在「清除浏览数据」中删除既有内容。

3. 浏览历史（可选）
   类别：访问过的网页标题、网址、时间与访问次数，最多 1000 条，仅存本机 SQLite。
   法律依据：GDPR Art. 6(1)(a) 明示同意。无痕模式不写入历史。

4. 启动时自动检查更新（可选）
   类别：应用版本号、User-Agent 与网络必然携带的 IP 地址，发送至 GitHub Releases API。
   法律依据：GDPR Art. 6(1)(a) 明示同意。
   未同意时不发起任何自动网络请求；你仍可在设置中手动单次检查更新。

5. 下载与更新通知（可选，Android 13+）
   类别：系统通知权限状态，用于显示本机下载进度与更新结果。
   法律依据：GDPR Art. 6(1)(a) 明示同意；拒绝不影响下载功能。

三、接收方与跨境传输
更新检查的接收方为 GitHub, Inc.（可能位于欧盟境外）；网页内容由你主动访问的站点与所选搜索引擎接收。
除此之外，本应用不向任何第三方传输个人数据，不销售数据，不进行自动化决策或用户画像。

四、保留期限
浏览历史最多保留 1000 条并可通过「清除浏览数据」立即删除；书签、稍后阅读与下载记录由你自行管理；
同意记录保留至你撤回或清除数据；下载文件保存在应用私有下载目录，可由你随时删除。

五、你的权利（GDPR Art. 15–22）
你有权访问、更正、删除、限制处理、反对处理、以结构化 JSON 导出并携带个人数据，
以及随时撤回同意（不影响撤回前基于同意进行的合法处理）。
所有操作均可在「设置 → 隐私与同意」中直接完成，无需联系维护者；
如认为处理违反法规，你有权向所在成员国数据保护监管机构投诉。

六、儿童
本应用不面向 16 岁以下儿童（GDPR Art. 8，成员国可规定 13–16 岁），不会有意收集儿童数据。

七、开源与源码
本应用以 GPL-3.0-only 发布，完整许可证文本与源代码获取方式见「设置 → 开源许可」。
源码仓库：https://github.com/Si-Yang-ME/qingzhou-browser
""".trimIndent()
}
