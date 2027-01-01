package io.github.yali58.commitdigest.persona;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 称号殿堂 — 60+ 称号按六维分数形状确定性授予。
 * 列表顺序即同稀有度内的优先级；mainTitle = 匹配到的最高稀有度的第一个。
 */
@Component
public class TitleRegistry {

    private record Entry(String name, String rarity, String flavor, Title.Cond cond) {}

    private static final List<Entry> ENTRIES = build();
    private static final List<Title> CATALOG = java.util.stream.IntStream.range(0, ENTRIES.size())
            .mapToObj(idx -> new Title(String.format("TITLE-%03d", idx + 1),
                    ENTRIES.get(idx).name(), ENTRIES.get(idx).rarity(), ENTRIES.get(idx).flavor()))
            .toList();

    public List<Title> match(Map<String, Integer> s) {
        int t = s.getOrDefault("throughput", 0), d = s.getOrDefault("depth", 0),
                b = s.getOrDefault("breadth", 0), i = s.getOrDefault("impact", 0),
                n = s.getOrDefault("nightOwl", 0), c = s.getOrDefault("consistency", 0);
        Map<String, Integer> f = new LinkedHashMap<>();
        f.put("t", t); f.put("d", d); f.put("b", b); f.put("i", i); f.put("n", n); f.put("c", c);

        List<Title> out = new ArrayList<>();
        for (int idx = 0; idx < ENTRIES.size(); idx++) {
            if (ENTRIES.get(idx).cond().test(f)) {
                out.add(CATALOG.get(idx));
            }
        }
        if (out.isEmpty()) {
            out.add(new Title("TITLE-000", "无名开发者", "common", "六维形状尚未成形，继续提交即可点亮称号"));
        }
        return out;
    }

    /** 图鉴：按编号精确检索 */
    public Title byId(String id) {
        String norm = id == null ? "" : id.trim().toUpperCase();
        if (!norm.matches("TITLE-\\d{3}")) return null;
        return CATALOG.stream().filter(t -> t.id().equals(norm)).findFirst().orElse(null);
    }

    /** 图鉴：关键词检索（名称/稀有度/条件注解包含即命中，大小写不敏感） */
    public List<Title> search(String keyword) {
        String k = keyword == null ? "" : keyword.trim().toLowerCase();
        if (k.isEmpty()) return List.of();
        return CATALOG.stream().filter(t ->
                t.name().toLowerCase().contains(k)
                        || t.rarity().toLowerCase().contains(k)
                        || t.flavor().toLowerCase().contains(k)).toList();
    }

    public List<Title> catalog() {
        return CATALOG;
    }

    public int size() {
        return CATALOG.size();
    }

    private static List<Entry> build() {
        List<Entry> L = new ArrayList<>();

        // ============ 隐藏组合 · 传说 ============
        L.add(new Entry("不眠代码兽", "legend", "产出 ≥70 且夜行 ≥70：深夜与高产的双重证明",
                f -> f.get("n") >= 70 && f.get("t") >= 70));
        L.add(new Entry("六边形战士", "legend", "六维全部 ≥55：没有短板的完整体",
                f -> f.get("t") >= 55 && f.get("d") >= 55 && f.get("b") >= 55
                        && f.get("i") >= 55 && f.get("n") >= 55 && f.get("c") >= 55));
        L.add(new Entry("吸血鬼协议栈", "legend", "夜行 ≥95：只在与太阳绝缘的时段活动",
                f -> f.get("n") >= 95));
        L.add(new Entry("日更苦行僧", "legend", "节奏 ≥90：比构建服务器还准时的男人",
                f -> f.get("c") >= 90));

        // ============ 单维巅峰 · 传说/史诗 ============
        L.add(new Entry("开源巨星", "legend", "影响力 ≥90：你的 star 是别人的天文数字",
                f -> f.get("i") >= 90));
        L.add(new Entry("代码永动机", "legend", "产出 ≥90：90 天提交从未停歇",
                f -> f.get("t") >= 90));
        L.add(new Entry("月光编译者", "legend", "夜行 ≥85：凌晨是你的主场",
                f -> f.get("n") >= 85));
        L.add(new Entry("人形 CI", "epic", "节奏 ≥80：每天准时 push，风雨无阻",
                f -> f.get("c") >= 80));
        L.add(new Entry("十八般武艺", "epic", "广度 ≥90：语言栏写不下你的技能",
                f -> f.get("b") >= 90));
        L.add(new Entry("一生一剑", "epic", "深度 ≥85：全部火力集中一个仓库",
                f -> f.get("d") >= 85));

        // ============ 高产维度 ============
        L.add(new Entry("提交狂魔", "epic", "产出 ≥75：commit 是你的呼吸",
                f -> f.get("t") >= 75));
        L.add(new Entry("深夜赛博法师", "epic", "夜行 ≥70：键盘在午夜后才真正苏醒",
                f -> f.get("n") >= 70));
        L.add(new Entry("凌晨四点半", "rare", "夜行 55–69：你见过这座城市凌晨的样子",
                f -> f.get("n") >= 55 && f.get("n") < 70));
        L.add(new Entry("间歇性火山", "rare", "产出 ≥75 且节奏 <15：爆发一次，休眠半年",
                f -> f.get("t") >= 75 && f.get("c") < 15));
        L.add(new Entry("吃老本大师", "rare", "影响力 ≥75 且产出 <15：仓库的星星比最近的 commit 多",
                f -> f.get("i") >= 75 && f.get("t") < 15));
        L.add(new Entry("无冕高产王", "rare", "产出 ≥70 且影响力 <15：产量惊人，无人围观",
                f -> f.get("t") >= 70 && f.get("i") < 15));
        L.add(new Entry("持久战专家", "rare", "产出 ≥60 且节奏 ≥60：量与律兼备",
                f -> f.get("t") >= 60 && f.get("c") >= 60));
        L.add(new Entry("脉冲式选手", "rare", "节奏 <10：要么爆发，要么消失",
                f -> f.get("c") < 10));
        L.add(new Entry("隐身模式", "rare", "产出 <10：90 天几乎查无此人",
                f -> f.get("t") < 10));

        // ============ 深度 × 广度 ============
        L.add(new Entry("全能宗师", "epic", "广度 ≥75 且深度 ≥75：既广且深，六边形预备役",
                f -> f.get("b") >= 75 && f.get("d") >= 75));
        L.add(new Entry("孤峰登顶者", "rare", "深度 ≥90 且广度 <40：一座山，挖到底",
                f -> f.get("d") >= 90 && f.get("b") < 40));
        L.add(new Entry("深夜多面手", "rare", "夜行 ≥60 且广度 ≥70：凌晨切换技术栈",
                f -> f.get("n") >= 60 && f.get("b") >= 70));
        L.add(new Entry("全栈游侠", "rare", "广度 ≥75：没有你不会的语言",
                f -> f.get("b") >= 75));
        L.add(new Entry("语言收藏家", "rare", "广度 60–74：每门语言都值得一件展品",
                f -> f.get("b") >= 60 && f.get("b") < 75));
        L.add(new Entry("知识广域漫游者", "rare", "广度 ≥85 且深度 <35：什么都会一点，什么都不深入",
                f -> f.get("b") >= 85 && f.get("d") < 35));
        L.add(new Entry("单语言原教旨主义者", "rare", "广度 <25：一门语言，一个信仰",
                f -> f.get("b") < 25));
        L.add(new Entry("深井挖掘者", "rare", "深度 70–84：主仓库就是你的道场",
                f -> f.get("d") >= 70 && f.get("d") < 85));
        L.add(new Entry("蒲公英开发者", "rare", "深度 <25：提交随风飘散在各个仓库",
                f -> f.get("d") < 25));
        L.add(new Entry("一门精进", "common", "广度 <40：少即是多",
                f -> f.get("b") < 40));
        L.add(new Entry("专注型选手", "common", "深度 55–69：火力集中",
                f -> f.get("d") >= 55 && f.get("d") < 70));

        // ============ 影响力 ============
        L.add(new Entry("代码界顶流", "epic", "影响力 ≥75：粉丝用十万计",
                f -> f.get("i") >= 75));
        L.add(new Entry("宗门领袖", "epic", "影响力 ≥85 且深度 ≥80：德高望重",
                f -> f.get("i") >= 85 && f.get("d") >= 80));
        L.add(new Entry("小有名气", "rare", "影响力 60–74：圈内人都认识你",
                f -> f.get("i") >= 60 && f.get("i") < 75));
        L.add(new Entry("扫地僧", "rare", "影响力 <20：实力无需粉丝证明",
                f -> f.get("i") < 20));
        L.add(new Entry("圈内知名", "common", "影响力 40–59：社区常客",
                f -> f.get("i") >= 40 && f.get("i") < 60));
        L.add(new Entry("隐世高手", "common", "影响力 <40：深藏功与名",
                f -> f.get("i") < 40));

        // ============ 作息 ============
        L.add(new Entry("晨型开发者", "rare", "夜行 <10：太阳升起前绝不打开终端",
                f -> f.get("n") < 10));
        L.add(new Entry("白昼行者", "common", "夜行 <5：作息健康得令人嫉妒",
                f -> f.get("n") < 5));
        L.add(new Entry("晚睡型选手", "common", "夜行 40–54：23 点只是热身",
                f -> f.get("n") >= 40 && f.get("n") < 55));
        L.add(new Entry("偶尔熬夜", "common", "夜行 25–39：deadline 才见的另一面",
                f -> f.get("n") >= 25 && f.get("n") < 40));
        L.add(new Entry("凌晨打卡机", "epic", "夜行 ≥70 且节奏 ≥65：深夜依然准时",
                f -> f.get("n") >= 70 && f.get("c") >= 65));
        L.add(new Entry("0 点预备役", "common", "夜行 60–69：00:00 是入场券",
                f -> f.get("n") >= 60 && f.get("n") < 70));

        // ============ 节奏 ============
        L.add(new Entry("打卡机成精", "rare", "节奏 65–79：提交记录像闹钟",
                f -> f.get("c") >= 65 && f.get("c") < 80));
        L.add(new Entry("灵感驱动型", "common", "节奏 <20：灵感不来，绝不动手",
                f -> f.get("c") < 20));
        L.add(new Entry("有节奏的开发者", "common", "节奏 50–64：稳定输出",
                f -> f.get("c") >= 50 && f.get("c") < 65));
        L.add(new Entry("节奏波动期", "common", "节奏 35–49：偶尔断更",
                f -> f.get("c") >= 35 && f.get("c") < 50));

        // ============ 产出 · 基础档 ============
        L.add(new Entry("高产码农", "rare", "产出 60–74：手速在线",
                f -> f.get("t") >= 60 && f.get("t") < 75));
        L.add(new Entry("稳定输出", "common", "产出 40–59：稳步推进",
                f -> f.get("t") >= 40 && f.get("t") < 60));
        L.add(new Entry("佛系养生型开发者", "common", "产出 <20：写代码不如喝枸杞",
                f -> f.get("t") < 20));
        L.add(new Entry("摸鱼证道者", "rare", "六维平均 <35：大道至简，摸鱼至臻",
                f -> (f.get("t") + f.get("d") + f.get("b") + f.get("i") + f.get("n") + f.get("c")) / 6.0 < 35));
        L.add(new Entry("中庸产出派", "common", "产出 45–59：不好大喜功",
                f -> f.get("t") >= 45 && f.get("t") < 60));

        return L;
    }
}
