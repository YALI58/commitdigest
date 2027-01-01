package io.github.yali58.commitdigest.persona;

import java.util.Map;

/**
 * 评级引擎 — 八阶段位制（格斗/音游式）。
 * 阈值与称号由引擎唯一决定，前端只渲染不计算。
 */
public final class RankEngine {

    private RankEngine() {}

    public record Rank(String letter, String cn, String color) {}

    /** 0-100 → 八阶评级。阈值右开区间：[95,100]=SSS [85,95)=SS [75,85)=S [65,75)=A
     *  [55,65)=B [45,55)=C [35,45)=D <35=E */
    public static Rank rankOf(int v) {
        if (v >= 95) return new Rank("SSS", "神话", "gold");
        if (v >= 85) return new Rank("SS", "传说", "gold");
        if (v >= 75) return new Rank("S", "史诗", "violet");
        if (v >= 65) return new Rank("A", "精英", "cyan");
        if (v >= 55) return new Rank("B", "熟练", "green");
        if (v >= 45) return new Rank("C", "进阶", "green-dim");
        if (v >= 35) return new Rank("D", "见习", "ink-dim");
        return new Rank("E", "新生", "ink-faint");
    }

    /** 六维加权战力：夜行×0.9（作息是形状不是强度），其余等权 */
    public static int powerOf(Map<String, Integer> s) {
        int t = s.getOrDefault("throughput", 0), d = s.getOrDefault("depth", 0),
                b = s.getOrDefault("breadth", 0), i = s.getOrDefault("impact", 0),
                n = s.getOrDefault("nightOwl", 0), c = s.getOrDefault("consistency", 0);
        double raw = (t + d + b + i + c) / 5.0 * 0.85 + n * 0.03;
        return (int) Math.round(Math.max(1, Math.min(99, raw)));
    }

    /** 战力等级：LV.1-99 */
    public static int levelOf(int power) {
        return Math.max(1, Math.min(99, power));
    }
}
