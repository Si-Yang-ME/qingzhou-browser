package com.siyang.qingzhou;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ReaderModeTest {

    @Test
    public void extractsTitleAndEscapesHtml() {
        String html = "<html><head><title>测试 &amp; 标题</title></head><body>"
                + "<p>这是一段足够长的中文正文内容，用于验证阅读器模式能够正确提取并保留段落文字，"
                + "同时过滤掉页面中可能存在的任何脚本和危险的标记内容。</p></body></html>";
        assertEquals("测试 &amp; 标题", ReaderMode.extractTitle(html, "https://example.com/article"));
        String reader = ReaderMode.toReaderHtml(html, "https://example.com/article", false);
        assertNotNull(reader);
        assertTrue(reader.contains("Content-Security-Policy"));
        assertTrue(reader.contains("这是一段足够长的中文正文内容"));
    }

    @Test
    public void stripsScriptsStylesAndRawMarkup() {
        String html = "<html><head><script>alert('xss')</script><style>body{color:red}</style></head>"
                + "<body><nav>导航导航导航导航导航</nav><p>正文内容必须足够长才能通过阅读器阈值检查，"
                + "因此这里写上一整段完整的句子用于确认脚本和样式没有进入最终阅读视图。</p>"
                + "<script>evil()</script></body></html>";
        String reader = ReaderMode.toReaderHtml(html, "https://example.com/post", true);
        assertNotNull(reader);
        assertFalse(reader.contains("alert("));
        assertFalse(reader.contains("evil()"));
        assertFalse(reader.contains("color:red"));
        assertFalse(reader.contains("导航导航"));
        assertTrue(reader.contains("<body class=\"dark\">"));
    }

    @Test
    public void escapesAngleBracketsFromSourceText() {
        String html = "<html><body><p>这里包含类似 &lt;img src=x onerror=alert(1)&gt; 的示例文本，"
                + "阅读器必须把它当成普通文字转义显示而不是重新解析成标签元素。</p></body></html>";
        String reader = ReaderMode.toReaderHtml(html, "https://example.com/safe", false);
        assertNotNull(reader);
        assertTrue(reader.contains("&lt;img src=x onerror=alert(1)&gt;"));
        assertFalse(reader.contains("<img src=x"));
    }

    @Test
    public void returnsNullForEmptyOrTrivialPages() {
        assertNull(ReaderMode.toReaderHtml(null, "https://example.com", false));
        assertNull(ReaderMode.toReaderHtml("<html><body><p>短</p></body></html>",
                "https://example.com", false));
    }
}
