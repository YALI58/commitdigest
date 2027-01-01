package io.github.yali58.commitdigest.tools;

import io.github.yali58.commitdigest.persona.RankEngine;
import io.github.yali58.commitdigest.persona.Title;
import io.github.yali58.commitdigest.persona.TitleRegistry;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 图鉴知识库检索工具 — 编号精确命中 + 关键词检索 + 体系说明，全部确定性数据 */
public class CodexTools {

    private final TitleRegistry registry;

    public CodexTools(TitleRegistry registry) {
        this.registry = registry;
    }

    @Tool(description = "称号图鉴·按编号精确检索。输入形如 TITLE-017 的图鉴编号，返回该称号的名称、稀有度、授予条件。编号必须严格匹配 TITLE-XXX 格式")
    public Map<String, Object> lookupTitle(
            @ToolParam(description = "图鉴编号，如 TITLE-017") String id) {
        Title t = registry.byId(id);
        Map<String, Object> out = new LinkedHashMap<>();
        if (t == null) {
            out.put("found", false);
            out.put("message", "图鉴中不存在编号 " + id + "（现有编号范围 TITLE-001 ~ TITLE-"
                    + String.format("%03d", registry.size()) + "）");
            return out;
        }
        out.put("found", true);
        out.put("id", t.id());
        out.put("name", t.name());
        out.put("rarity", t.rarity());
        out.put("condition", t.flavor());
        return out;
    }

    @Tool(description = "称号图鉴·关键词检索。按称号名、稀有度（legend/epic/rare/common）或条件关键词模糊搜索，返回命中列表")
    public List<Map<String, Object>> searchTitles(
            @ToolParam(description = "关键词，如 赛博 / 传说 / 夜行") String keyword) {
        return registry.search(keyword).stream().<Map<String, Object>>map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.id());
            m.put("name", t.name());
            m.put("rarity", t.rarity());
            m.put("condition", t.flavor());
            return m;
        }).toList();
    }

    @Tool(description = "查询八阶评级体系：SSS/SS/S/A/B/C/D/E 的分值阈值与阶级名。回答评级相关问题的唯一权威来源")
    public Map<String, Object> rankSystem() {
        Map<String, Object> out = new LinkedHashMap<>();
        int[] th = {95, 85, 75, 65, 55, 45, 35};
        String[] letters = {"SSS", "SS", "S", "A", "B", "C", "D", "E"};
        String[] cns = {"神话", "传说", "史诗", "精英", "熟练", "进阶", "见习", "新生"};
        List<Map<String, Object>> tiers = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Map<String, Object> tier = new LinkedHashMap<>();
            tier.put("rank", letters[i]);
            tier.put("name", cns[i]);
            tier.put("min", i == 7 ? 0 : th[i]);
            tier.put("max", i == 0 ? 100 : th[i - 1] - 1);
            tiers.add(tier);
        }
        out.put("tiers", tiers);
        out.put("powerFormula", "综合战力 = 五维均值×0.85 + 夜行指数×0.03，取整并限幅 1-99");
        return out;
    }

    @Tool(description = "查询六维属性的定义与计分口径：每维从什么真实数据算出。回答属性口径问题的唯一权威来源")
    public Map<String, Object> dimensionDefs() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("throughput", "产出力：近90天 commit 总量，log10(1+总量)/3×100");
        out.put("depth", "专注深度：25 + 主力仓库提交集中度×45 + min(30, 账号年龄×5)");
        out.put("breadth", "技术广度：25 + 仓库语言种类数×15");
        out.put("impact", "影响力：log10(1+粉丝数+star总数)/6×100");
        out.put("nightOwl", "夜行指数：0-6点提交占比×140");
        out.put("consistency", "节奏稳定：活跃天数/90×0.8 + 活跃>3天加20");
        out.put("dataWindow", "所有维度基于近 90 天 GitHub 公开数据");
        return out;
    }
}
