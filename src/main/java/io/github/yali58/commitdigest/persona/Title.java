package io.github.yali58.commitdigest.persona;

import java.util.Map;

/** 称号 — id 图鉴编号(TITLE-001) / rarity 稀有度(legend|epic|rare|common) / flavor 徽章注解 */
public record Title(String id, String name, String rarity, String flavor) {

    /** 六维分数 → 是否授予 */
    @FunctionalInterface
    public interface Cond {
        boolean test(Map<String, Integer> scores);
    }
}
