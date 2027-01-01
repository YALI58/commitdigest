package io.github.yali58.commitdigest.persona;

import java.util.Map;

/** Agent 的结构化输出 — Spring AI entity() 自动反序列化 */
public record PersonaReport(
        String aiTitle,
        String tagline,
        Map<String, Integer> scores,
        Map<String, String> dimensionComments,
        String verdict,
        String shareText
) {}
