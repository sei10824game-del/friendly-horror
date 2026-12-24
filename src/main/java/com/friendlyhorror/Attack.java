package com.friendlyhorror;

import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;

/**
 * 攻撃1種類。id はアニメーション名と同じ。hits は「モーションが当たる瞬間」のtickで、その都度 act が呼ばれる。
 * min/max は届く距離(ブロック)、cd は再使用までのtick、weight は選ばれやすさ。
 */
public record Attack(String id, int len, int[] hits, double min, double max, int cd, int weight, Predicate<HorrorAlly> when, Act act) {
    @FunctionalInterface public interface Act { void run(HorrorAlly self, LivingEntity target, int hit); }
    static int[] at(int... t) { return t; }
}
