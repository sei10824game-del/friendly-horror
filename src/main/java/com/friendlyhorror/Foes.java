package com.friendlyhorror;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

/** 「だれが敵か」の判定。他MODのホラーは敵対モブとして作られていないことが多いので、種族・行動・名前の3通りで見る。 */
public final class Foes {
    private Foes() {}
    // ponytail: 種類ごとに1度だけ判定して覚える。設定変更はワールドの入り直しではなく再起動で反映
    /** 設定ファイルを作り直さなくても効く、後から足した名前。Long Horse は人を守る側なので入れない。 */
    private static final List<String> KNOWN = List.of("the_knocker:", "mimicer", "apollyon", "hatted_guest", "hattedguest", "cat_in_the_hat", "catinthehat");
    static final Map<EntityType<?>, Boolean> HORROR = new ConcurrentHashMap<>();

    /** 名前からホラーと分かる他MODのエンティティか。設定 horrorIds / harmlessIds で足し引きできる。 */
    public static boolean horror(Entity e) {
        return !(e instanceof HorrorAlly || e instanceof Player || e instanceof Projectile) && HORROR.computeIfAbsent(e.getType(), t -> {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(t).toString();
            return !id.startsWith("minecraft:") && (has(FriendlyHorror.HORROR_IDS.get(), id) || has(KNOWN, id)) && !has(FriendlyHorror.HARMLESS_IDS.get(), id);
        });
    }
    private static boolean has(List<? extends String> l, String id) { return l.stream().anyMatch(id::contains); }

    /** 生まれつき敵の種類か(中立モブは除く)。 */
    static boolean born(Entity e) { return !(e instanceof NeutralMob) && (e instanceof Enemy || e.getType().getCategory() == MobCategory.MONSTER || horror(e)); }
    static boolean protectedFrom(Entity e) { return e instanceof Player || e instanceof HorrorAlly || e instanceof AbstractVillager || e instanceof ArmorStand || e instanceof OwnableEntity o && o.getOwnerUUID() != null; }

    /** 普通の攻撃では倒せない相手。狙えない(生物でない・無敵・攻撃対象外)か、当てても傷つかない。 */
    static boolean untouchable(Entity e) {
        if (!(e instanceof LivingEntity l)) return horror(e);
        return !(e instanceof EnderDragon) && l.isAlive() && HorrorAlly.isHostile(l) && !shielded(l) && (l.isInvulnerable() || !l.isAttackable() || l.getPersistentData().getInt("fh_immune") >= 4
                || !(l instanceof Enemy) && horror(l) && l.getMaxHealth() >= 1000); // 倒される前提で作られていないホラー(実質不死)
    }
    /** バニラのボスの、登場中だけの無敵時間。これは「傷つかない敵」に数えない。 */
    static boolean shielded(LivingEntity l) { return l instanceof WitherBoss w && w.getInvulnerableTicks() > 0 || l instanceof Warden && (l.hasPose(Pose.EMERGING) || l.hasPose(Pose.DIGGING)); }
}
