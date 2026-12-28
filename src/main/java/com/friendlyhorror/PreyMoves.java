package com.friendlyhorror;

import static com.friendlyhorror.ExtraMoves.at;
import static com.friendlyhorror.Moves.*;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** 怯えた獲物にだけ使う技。逃げる・すくむ・うずくまる敵を、キャラごとのやり方で弄ぶ。落ち着いている敵とボスには出さない。 */
final class PreyMoves {
    private PreyMoves() {}
    static final Set<String> IDS = new HashSet<>();

    private static Attack prey(String id, int len, int[] hits, double max, Attack.Act act) {
        IDS.add(id);
        return new Attack(id, len, hits, 0, max, 200, 9, s -> s.getTarget() != null && scared(s.getTarget()), (s, t, i) -> { if (i == 0 || s.distanceTo(t) < 14) act.run(s, t, i); });
    }
    static boolean scared(LivingEntity t) { return light(t) && (Dread.of(t) >= Dread.SCARED || t.hasEffect(FriendlyHorror.TERROR.get())); }
    private static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * .55, 0); }
    /** 手の届く所まで詰める。逃げていれば、行く手に立つ。 */
    private static void close(HorrorAlly s, LivingEntity t) { double r = off(s, 1.1); if (s.distanceTo(t) > r + 1.5) teleport(s, around(t, r, 0), t); }
    /** 逃げた敵の方を、目の前へ連れ戻す。 */
    private static void bring(HorrorAlly s, LivingEntity t) {
        if (!light(t) || !HorrorAlly.isHostile(t)) return;
        Vec3 p = stand(s.level(), ahead(s, 1.4 + t.getBbWidth() / 2), t.getType()); if (p == null) return;
        t.stopRiding(); t.teleportTo(p.x, p.y, p.z); t.setDeltaMovement(Vec3.ZERO); lookAt(t, s);
    }
    /** 自分の居ない場所から声を出す。 */
    private static void echo(HorrorAlly s, Vec3 p, float pitch) { if (s.level() instanceof ServerLevel l) l.playSound(null, p.x, p.y, p.z, FriendlyHorror.sound(s.kind, "ambient"), SoundSource.NEUTRAL, 1.3f, pitch); }
    /** 獲物とその周りの敵を、近い順に1体ずつ。1体しか居なければ、いつも同じ相手。 */
    private static LivingEntity nth(HorrorAlly s, LivingEntity t, double r, int i) {
        List<LivingEntity> l = foes(s, t.position(), r).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(t))).toList(); return l.isEmpty() ? t : l.get(i % l.size());
    }

    // --- The Parallel Stalker から借りる怪物が、性質に合わせて1つずつ持つ ---
    private static final Attack
        NEXT_FRAME = prey("next_frame", 40, at(6, 13, 20, 30), 14, (s, t, i) -> { teleport(s, around(t, new double[]{5, 3, 1.7, .8}[i], 0), t); lookAt(t, s); slow(t, 12, 9); hit(s, t, i == 3 ? 8 : 1, i == 3 ? .8 : 0); sfx(s, i == 3 ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.UI_BUTTON_CLICK.value(), .5f); }),
        COME_BACK_HERE = prey("come_back_here", 42, at(8, 18, 31), 14, (s, t, i) -> { if (i < 2) { fx(s, ParticleTypes.SQUID_INK, mid(t), 20, .4); bring(s, t); slow(t, 14, 6); } hit(s, t, i == 2 ? 8 : 2, i == 2 ? .8 : 0); sfx(s, i == 2 ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.CHORUS_FRUIT_TELEPORT, .5f); }),
        ALL_AROUND_YOU = prey("all_around_you", 42, at(6, 12, 18, 24, 33), 14, (s, t, i) -> { teleport(s, around(t, i == 4 ? .9 : 1.8, 144 * i), t); lookAt(t, s); hit(s, t, i == 4 ? 6 : 1.5, i == 4 ? .7 : 0); effect(t, MobEffects.CONFUSION, 60, 0); sfx(s, SoundEvents.GLASS_PLACE, .5f + i * .15f); }),
        ON_PAUSE = prey("on_pause", 44, at(8, 21, 28, 36), 10, (s, t, i) -> { if (i == 0) { for (LivingEntity e : foes(s, t.position(), 7)) { slow(e, 30, 9); weak(e, 30); } sfx(s, SoundEvents.NOTE_BLOCK_HAT.value(), .5f); hit(s, t, 1, 0); } else { close(s, t); hit(s, t, i == 3 ? 7 : 3, i == 3 ? .7 : 0); fx(s, ParticleTypes.SWEEP_ATTACK, mid(t), 1, .2); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f); } });

    static List<Attack> of(String id) {
        return switch (id) {
            case "herobrine" -> List.of( // 1体ずつ指をさす。さされた者から順に燃え上がる
                prey("you_and_you", 44, at(10, 19, 28, 37), 14, (s, t, i) -> { LivingEntity e = nth(s, t, 9, i); face(s, e); lookAt(e, s); pinned(e, 14); e.setSecondsOnFire(3); hit(s, e, i == 3 ? 7 : 3, 0); fx(s, ParticleTypes.SOUL_FIRE_FLAME, mid(e), 18, .3); sfx(s, SoundEvents.FIRECHARGE_USE, .5f + i * .1f); }));
            case "entity_303" -> List.of( // 同じ一撃を、同じ形のまま何度も貼り付ける
                prey("paste_paste_paste", 40, at(8, 12, 16, 20, 31), 9, (s, t, i) -> { close(s, t); slow(t, 10, 9); hit(s, t, i == 4 ? 6 : 2, i == 4 ? 1 : 0); if (i == 4) strip(t); fx(s, ParticleTypes.ELECTRIC_SPARK, mid(t), 12, .3); sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), i == 4 ? .5f : 1.2f); }));
            case "null_entity" -> List.of( // 群れの全員の背後に、順番に立つ
                prey("behind_every_one", 46, at(8, 17, 26, 37), 14, (s, t, i) -> { LivingEntity e = i == 3 ? t : nth(s, t, 8, i); teleport(s, behind(e, .8), e); blind(e, 50); hit(s, e, i == 3 ? 7 : 3, 0); fx(s, ParticleTypes.SQUID_INK, mid(e), 14, .3); sfx(s, SoundEvents.WARDEN_HEARTBEAT, .6f + i * .1f); }));
            case "steve_dweller" -> List.of( // 怯えた匂いを嗅ぎ当て、四つん這いで一直線に来る
                prey("smell_of_fear", 46, at(12, 22, 29, 37), 12, (s, t, i) -> { if (i == 0) { slow(t, 20, 3); hit(s, t, 1, 0); sfx(s, SoundEvents.SNIFFER_SNIFFING, .6f); } else { if (i == 1) push(s, dir(s, t).scale(.9)); close(s, t); hit(s, t, i == 3 ? 6 : 3, i == 3 ? .8 : 0); bleed(t, false); blood(s, t, 6); sfx(s, SoundEvents.GENERIC_EAT, .5f); } }));
            case "green_steve" -> List.of( // 背後でシューッと鳴る。振り返ると居ない。最後は正面に居る
                prey("hiss_behind", 46, at(9, 19, 29, 38), 14, (s, t, i) -> { if (i < 3) { teleport(s, behind(t, 1), t); slow(t, 14, 4); hit(s, t, 1, 0); sfx(s, SoundEvents.CREEPER_PRIMED, .7f + i * .2f); s.later(4, () -> lookAt(t, s)); } else { teleport(s, around(t, .9, 0), t); hit(s, t, 10, 1.3); fx(s, ParticleTypes.POOF, mid(t), 16, .4); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f); } }));
            case "giant_alex" -> List.of( // かがんで息を吸い、逃げる敵を口元まで吸い寄せてから吹き飛ばす
                prey("long_breath", 50, at(12, 23, 37), 11, (s, t, i) -> { for (LivingEntity e : cone(s, 12, 55)) { if (i < 2) { pull(s, e, .2); hit(s, e, 1, 0); fx(s, ParticleTypes.CLOUD, mid(e), 8, .3); } else hit(s, e, 9, 2); } if (i == 2) for (int k = 1; k < 6; k++) fx(s, ParticleTypes.CLOUD, ahead(s, k * 1.2).add(0, 1.2, 0), 8, .2 + k * .12); sfx(s, i < 2 ? SoundEvents.PHANTOM_AMBIENT : SoundEvents.ENDER_DRAGON_FLAP, .4f); }));
            case "white_enderman" -> List.of( // どこまで逃げても、手招き一つで目の前へ戻される
                prey("there_is_no_away", 46, at(8, 17, 26, 37), 14, (s, t, i) -> { if (i < 3) { fx(s, ParticleTypes.PORTAL, mid(t), 30, .4); bring(s, t); slow(t, 8, 2); hit(s, t, 2, 0); sfx(s, SoundEvents.ENDERMAN_TELEPORT, .6f + i * .2f); } else { hit(s, t, 8, 1); sfx(s, SoundEvents.ENDERMAN_SCREAM, .7f); } }));
            case "cave_dweller" -> List.of( // 背中を駆け上がって追い越し、正面から戻ってくる
                prey("over_your_back", 42, at(9, 17, 31), 14, (s, t, i) -> { if (i == 0) { teleport(s, behind(t, .8), t); hit(s, t, 4, 0); bleed(t, false); } else if (i == 1) { teleport(s, around(t, 2.6, 0), t); slow(t, 20, 6); lookAt(t, s); hit(s, t, 1, 0); dust(s, 20); } else { leap(s, t, .3); hit(s, t, 8, .6); blood(s, t, 10); } sfx(s, SoundEvents.SPIDER_STEP, .5f); }));
            case "goatman" -> List.of( // 逃げる敵の隣を、同じ速さで走る。こちらを見たまま
                prey("running_beside_you", 46, at(8, 16, 24, 36), 14, (s, t, i) -> { if (i < 3) { teleport(s, around(t, 1, 90), t); terror(s, t, 40); hit(s, t, 1, 0); dust(s, 8); sfx(s, SoundEvents.GOAT_STEP, .5f); } else { hit(s, t, 10, 1.5); sfx(s, SoundEvents.GOAT_RAM_IMPACT, .6f); } }));
            case "fog_man" -> List.of( // 霧の輪の中では、どちらへ逃げても彼に突き当たる
                prey("every_direction", 46, at(8, 16, 24, 36), 14, (s, t, i) -> { teleport(s, around(t, i == 3 ? .7 : 1.1, 120 * i), t); blind(t, 40); hit(s, t, i == 3 ? 8 : 2, i == 3 ? 0 : .4); if (i == 3) slow(t, 60, 4); for (int k = 0; k < 8; k++) fx(s, ParticleTypes.CLOUD, around(t, 2.6, k * 45).add(0, .8, 0), 3, .3); sfx(s, SoundEvents.PHANTOM_FLAP, .4f + i * .1f); }));
            case "verity" -> List.of( // 「行かないで」 先回りして転がり、足にすがりつく
                prey("do_not_leave_me", 42, at(8, 18, 31), 14, (s, t, i) -> { if (i == 0) { teleport(s, around(t, 1.4, 0), t); slow(t, 26, 5); hit(s, t, 1, 0); voice(s); } else if (i == 1) { pull(s, t, .2); weak(t, 100); hit(s, t, 3, 0); fx(s, ParticleTypes.SPLASH, mid(s), 16, .3); sfx(s, SoundEvents.ALLAY_HURT, .8f); } else { hit(s, t, 9, .9); sfx(s, SoundEvents.ALLAY_HURT, .4f); } }));
            case "verity_demon" -> List.of( // 目を覆って背を向け、逃げる時間をくれる。数え終わるまで
                prey("run_if_you_like", 54, at(26, 32, 38, 45), 14, (s, t, i) -> { if (i == 0) teleport(s, around(t, .9, 0), t); if (i < 3) { hit(s, t, 3, 0); bleed(t, false); fx(s, ParticleTypes.SWEEP_ATTACK, mid(t), 1, .2); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f + i * .1f); } else scare(s, t, 6, ParticleTypes.SMOKE); }));
            case "parallel_stalker" -> List.of( // 敵の影になりすまし、足元から起き上がる
                prey("your_shadow", 42, at(10, 22, 32), 14, (s, t, i) -> { if (i == 0) { teleport(s, around(t, .3, 180), t); slow(t, 26, 5); hit(s, t, 1, 0); fx(s, ParticleTypes.SQUID_INK, t.position(), 14, .5); sfx(s, SoundEvents.BOOK_PAGE_TURN, .4f); s.later(7, () -> { if (t.isAlive()) teleport(s, t.position(), t); }); } else { hit(s, t, i == 1 ? 5 : 7, i == 1 ? 0 : .7); bleed(t, false); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .6f); } }));
            case "kuchisake" -> List.of( // ハサミを地面に引きずって歩く。その音が止まった時、下から斬り上げる
                prey("dragging_blades", 48, at(8, 16, 24, 37), 10, (s, t, i) -> { if (i < 3) { push(s, dir(s, t).scale(.3)); slow(t, 16, 2); terror(s, t, 40); hit(s, t, 1, 0); fx(s, ParticleTypes.CRIT, s.position().add(0, .1, 0), 14, .3); sfx(s, SoundEvents.GRINDSTONE_USE, .5f); } else { close(s, t); hit(s, t, 10, 0); toss(t, .42); bleed(t, true); blood(s, t, 16); sfx(s, SoundEvents.SHEEP_SHEAR, .5f); } }));
            case "teketeke" -> List.of( // 背中を肘でよじ登り、頭の上から逆さに覗き込む
                prey("up_your_spine", 46, at(8, 16, 24, 35), 14, (s, t, i) -> { if (i == 0) teleport(s, behind(t, .3), t); if (i < 3) { slow(t, 16, 6); hit(s, t, 2, 0); bleed(t, false); sfx(s, SoundEvents.WOOD_HIT, .5f + i * .2f); } else { blind(t, 40); scare(s, t, 7, ParticleTypes.SMOKE); } }));
            case "hachishaku" -> List.of( // よしよし、と頭を撫でる。三度目の次に、そのまま押し込む
                prey("pat_on_the_head", 48, at(10, 18, 26, 38), 9, (s, t, i) -> { close(s, t); pinned(t, 16); if (i < 3) { hit(s, t, 1, 0); terror(s, t, 40); fx(s, ParticleTypes.SNOWFLAKE, mid(t), 8, .3); if (i == 0) voice(s); sfx(s, SoundEvents.WOOL_STEP, .6f); } else { hit(s, t, 10, 0); dust(s, 24); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f); } }));
            case "kunekune" -> List.of( // 遠くで手を振る。見てしまった敵の方から、歩いて来る
                prey("come_and_see", 50, at(10, 20, 30, 41), 14, (s, t, i) -> { if (i == 0) { teleport(s, around(t, 5, 0), t); lookAt(t, s); hit(s, t, 1, 0); } else if (i < 3) { lookAt(t, s); pull(s, t, .17); effect(t, MobEffects.CONFUSION, 80, 0); hit(s, t, 1, 0); } else for (LivingEntity e : foes(s, s.position(), 4)) { hit(s, e, 9, .5); madness(s, e, 80); } sfx(s, SoundEvents.PHANTOM_FLAP, .4f + i * .1f); }));
            case "knell" -> List.of( // 鐘が音もなく揺れる。三拍おいて、怯えた者にだけ深く届く
                prey("silent_toll", 50, at(10, 22, 38), 10, (s, t, i) -> { if (i < 2) for (LivingEntity e : foes(s, s.position(), 11)) { slow(e, 20, 3); hit(s, e, 1, 0); } else { for (int k = 1; k < 4; k++) wave(s, k * 3, ParticleTypes.NOTE); for (LivingEntity e : foes(s, s.position(), 11)) hit(s, e, scared(e) ? 10 : 5, .3); sfx(s, SoundEvents.BELL_BLOCK, .3f); } }));
            case "hauler" -> List.of( // 隠れた壁を、三方から叩く。四度目に破って入る
                prey("no_wall_is_enough", 52, at(10, 20, 30, 42), 14, (s, t, i) -> { if (i < 3) { Vec3 p = around(t, 1.6, 120 * i + 60); pinned(t, 13); hit(s, t, 1.5, 0); Dread.add(t, 8, s); fx(s, ParticleTypes.POOF, p.add(0, 1, 0), 12, .3); if (s.level() instanceof ServerLevel l) l.playSound(null, p.x, p.y, p.z, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.NEUTRAL, 1.2f, .4f); } else { close(s, t); ring(s, t.position(), 3, 9, .8); dust(s, 40); sfx(s, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .4f); } }));
            case "pickett" -> List.of( // 隠れた獲物の前を二度通り過ぎる。三度目は、もう覗き込んでいる
                prey("hide_and_seek", 52, at(10, 20, 30, 41), 14, (s, t, i) -> { if (i < 2) { teleport(s, around(t, 3, i == 0 ? 60 : -60), t); slow(t, 14, 8); hit(s, t, 1, 0); sfx(s, SoundEvents.SNIFFER_SNIFFING, .6f); } else if (i == 2) { slow(t, 14, 9); hit(s, t, 1, 0); Dread.add(t, 12, s); } else { teleport(s, around(t, .9, 0), t); lookAt(t, s); hit(s, t, 10, .6); sfx(s, SoundEvents.RAVAGER_ATTACK, .6f); } }));
            case "tangle" -> List.of( // 離れた所から、ただ見つめる。目を逸らした隙に、もう巻き付いている
                prey("outside_the_window", 52, at(8, 22, 38), 14, (s, t, i) -> { if (i < 2) { if (i == 0) teleport(s, around(t, 4.5, 0), t); lookAt(t, s); slow(t, 18, 9); hit(s, t, 1, 0); Dread.add(t, 10, s); sfx(s, SoundEvents.ELYTRA_FLYING, 1.8f); } else { close(s, t); grab(s, t, 1.2, .6); hit(s, t, 9, 0); s.later(8, () -> { if (s.held() == t) s.release(); }); fx(s, ParticleTypes.ELECTRIC_SPARK, mid(t), 24, .5); sfx(s, SoundEvents.LEASH_KNOT_PLACE, .4f); } }));
            case "true_form" -> List.of( // どこへ逃げても、足音の間に入っている
                prey("no_place_to_hide", 58, at(12, 24, 36, 47), 14, (s, t, i) -> { if (i < 3) { for (LivingEntity e : foes(s, t.position(), 5)) { slow(e, 16, 4); hit(s, e, 1.5, 0); toss(e, .25); } } else for (LivingEntity e : foes(s, t.position(), 3.6)) hit(s, e, 9, .8); fx(s, ParticleTypes.CLOUD, t.position(), 24, 1.6); dust(s, 40); sfx(s, SoundEvents.GENERIC_EXPLODE, .6f - i * .06f); }));
            case "midnight_lurker" -> List.of( // 狂気が進むたび、近い。最後の段階で、顔が目の前にある
                prey("seven_stages", 56, at(8, 16, 24, 32, 44), 15, (s, t, i) -> { teleport(s, around(t, i == 4 ? .9 : 5.5 - i * 1.2, i == 4 ? 0 : i * 80), t); lookAt(t, s); slow(t, 14, 9); hit(s, t, i == 4 ? 9 : 1, i == 4 ? .6 : 0); Dread.add(t, 6, s); fx(s, ParticleTypes.SQUID_INK, mid(s), 16, .4); sfx(s, i == 4 ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.WARDEN_HEARTBEAT, .5f + i * .12f); }));
            case "omineye" -> List.of( // どこへ隠れても、瞳がついてくる
                prey("the_pupil_follows", 54, at(10, 20, 30, 43), 15, (s, t, i) -> { if (i < 3) { lookAt(t, s); slow(t, 14, 4 + i * 2); effect(t, net.minecraft.world.effect.MobEffects.GLOWING, 100, 0); hit(s, t, 1.5, 0); Dread.add(t, 9, s); sfx(s, SoundEvents.ELDER_GUARDIAN_AMBIENT, .8f - i * .1f); } else { close(s, t); ring(s, t.position(), 2.6, 9, .9); dust(s, 40); sfx(s, SoundEvents.ANVIL_LAND, .5f); } }));
            case "obfuscated" -> List.of( // 怯えた心臓の音は、よく聞こえる
                prey("your_heart_is_loud", 52, at(9, 18, 27, 40), 14, (s, t, i) -> { if (i < 3) { echo(s, around(t, 2.5 - i * .6, 120 * i), .8f); pinned(t, 13); hit(s, t, 1, 0); Dread.add(t, 9, s); sfx(s, SoundEvents.WARDEN_HEARTBEAT, 1 + i * .2f); } else { teleport(s, around(t, .9, 180), t); hit(s, t, 10, .3); bleed(t, true); sfx(s, SoundEvents.SHEEP_SHEAR, .4f); } }));
            case "void_stalker" -> List.of( // 光の中へ逃げろ。間に合えば、だが
                prey("run_for_the_light", 54, at(10, 20, 30, 42), 15, (s, t, i) -> { if (i < 3) { if (i == 0) teleport(s, around(t, 4.5, 180), t); else push(s, dir(s, t).scale(.8)); blind(t, 30); terror(s, t, 12); hit(s, t, 1, 0); fx(s, ParticleTypes.SCULK_SOUL, mid(s), 12, .5); sfx(s, SoundEvents.WARDEN_ANGRY, .7f + i * .1f); } else { teleport(s, around(t, 1, 0), t); hit(s, t, 10, .5); sfx(s, SoundEvents.PLAYER_ATTACK_CRIT, .4f); } }));
            case "soul_weaver" -> List.of( // ほつれた糸を引くと、獲物が一歩ずつ戻ってくる
                prey("a_loose_thread", 52, at(9, 17, 25, 33, 42), 14, (s, t, i) -> { for (int k = 1; k < 8; k++) fx(s, ParticleTypes.SOUL, mid(s).lerp(mid(t), k / 7.), 1, .03); if (i < 4) { if (i == 3) bring(s, t); else pull(s, t, .9); slow(t, 12, 4); hit(s, t, 1.5, 0); sfx(s, SoundEvents.LEASH_KNOT_PLACE, .5f + i * .15f); } else { hit(s, t, 9, .4); sfx(s, SoundEvents.SKELETON_HURT, .3f); } }));
            case "masked_hunter" -> List.of( // 走れ。どの逃げ道にも、罠が置いてある
                prey("run_little_deer", 54, at(9, 19, 29, 42), 15, (s, t, i) -> { if (i < 3) { terror(s, t, 9); fx(s, ParticleTypes.CRIT, t.position(), 10, .4); hit(s, t, 2, 0); slow(t, 8, 5); sfx(s, SoundEvents.IRON_TRAPDOOR_CLOSE, .5f + i * .1f); } else { teleport(s, around(t, 1.1, 180), t); hit(s, t, 10, 0); bleed(t, true); toss(t, .5); sfx(s, SoundEvents.GOAT_RAM_IMPACT, .4f); } }));
            case "false_hydra" -> List.of( // 仲間が一人ずつ、居なかったことになる
                prey("there_were_more_of_us", 58, at(10, 21, 32, 45), 15, (s, t, i) -> { LivingEntity e = nth(s, t, 8, i); if (i < 3) { slow(e, 16, 8); blind(e, 60); hit(s, e, 3, 0); fx(s, ParticleTypes.NOTE, mid(e).add(0, 1, 0), 6, .3); fx(s, ParticleTypes.POOF, mid(e), 14, .3); echo(s, e.position(), .7f + i * .1f); } else { close(s, t); hit(s, t, 9, .6); sfx(s, SoundEvents.PHANTOM_BITE, .3f); } }));
            case "maniac" -> List.of( // 3つ数えてやる。2までしか数えない
                prey("i_will_count_to_three", 54, at(12, 26, 34), 14, (s, t, i) -> { if (i < 2) { terror(s, t, 14); hit(s, t, 1, 0); sfx(s, i == 0 ? SoundEvents.LEVER_CLICK : SoundEvents.IRON_TRAPDOOR_CLOSE, 1.3f); Dread.add(t, 9, s); } else { for (LivingEntity e : foes(s, t.position(), 1.8)) hit(s, e, 11, 1.4); fx(s, ParticleTypes.LARGE_SMOKE, ahead(s, 1.4).add(0, 1.4, 0), 18, .2); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.5f); } }));
            case "death_maw" -> List.of( // 逃げる足の下が、少しずつ沈んでいく
                prey("the_floor_is_hungry", 52, at(9, 18, 27, 39), 14, (s, t, i) -> { if (i < 3) { slow(t, 14, 3 + i * 3); fx(s, ParticleTypes.CLOUD, t.position(), 14 + i * 8, .5); hit(s, t, 1.5, 0); Dread.add(t, 8, s); sfx(s, SoundEvents.ROOTED_DIRT_BREAK, .6f - i * .1f); } else { teleport(s, t.position(), t); for (LivingEntity e : foes(s, s.position(), 2.4)) { hit(s, e, 9, 0); toss(e, .7); } dust(s, 50); sfx(s, SoundEvents.PHANTOM_BITE, .3f); } }));
            case "hollowed" -> List.of( // 木の間を逃げる。どの木も、首をこちらへ曲げる
                prey("every_tree_turns", 54, at(9, 19, 29, 42), 15, (s, t, i) -> { teleport(s, around(t, i == 3 ? 1.4 : 3.2, 120 * i), t); lookAt(t, s); slow(t, 14, 7); hit(s, t, i == 3 ? 9 : 1, i == 3 ? .5 : 0); fx(s, ParticleTypes.SPORE_BLOSSOM_AIR, s.position().add(0, 2.4, 0), 16, .8); sfx(s, i == 3 ? SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR : SoundEvents.WOODEN_DOOR_OPEN, .3f + i * .05f); }));
            case "forsaken" -> List.of( // 足音のすぐ後ろで、地面が盛り上がりながらついてくる
                prey("something_under_the_grass", 52, at(8, 16, 24, 32, 41), 14, (s, t, i) -> { if (i < 4) { fx(s, ParticleTypes.CLOUD, around(t, 3.2 - i * .8, 180), 16, .3); terror(s, t, 9); hit(s, t, 1, 0); sfx(s, SoundEvents.GRAVEL_BREAK, .5f + i * .1f); } else { teleport(s, around(t, .9, 180), t); hit(s, t, 10, 0); toss(t, .6); dust(s, 40); sfx(s, SoundEvents.RAVAGER_ATTACK, .7f); } }));
            case "wood_shade" -> List.of( // 逃げ道の木が、一本ずつ増えていく
                prey("lost_in_the_woods", 54, at(10, 20, 30, 42), 14, (s, t, i) -> { if (i < 3) { for (int k = 0; k < 3; k++) fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DARK_OAK_LOG.defaultBlockState()), around(t, 1.8, 120 * k + 40 * i).add(0, 1, 0), 16, .3); slow(t, 14, 4 + i * 2); hit(s, t, 1.5, 0); effect(t, net.minecraft.world.effect.MobEffects.CONFUSION, 80, 0); sfx(s, SoundEvents.ROOTED_DIRT_BREAK, .4f); } else { teleport(s, around(t, 1, 0), t); hit(s, t, 9, .6); bleed(t, false); sfx(s, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .4f); } }));
            case "showman" -> List.of( // 客席から一人選び、杖で首を引っかけて舞台へ上げる
                prey("volunteer_please", 46, at(10, 22, 34), 14, (s, t, i) -> { if (i == 0) { bring(s, t); slow(t, 26, 9); hit(s, t, 1, 0); fx(s, ParticleTypes.POOF, mid(t), 12, .3); sfx(s, SoundEvents.FISHING_BOBBER_RETRIEVE, .6f); } else if (i == 1) { for (LivingEntity e : foes(s, s.position(), 9)) { lookAt(e, s); terror(s, e, 50); } hit(s, t, 2, 0); fx(s, ParticleTypes.FIREWORK, mid(s).add(0, 1.4, 0), 20, .2); sfx(s, SoundEvents.NOTE_BLOCK_BELL.value(), .8f); } else { hit(s, t, 10, 1.3); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f); } }));
            case "borrowed_voice" -> List.of( // 体中の口が、順番に笑い出す
                prey("every_mouth_laughs", 46, at(8, 13, 18, 23, 35), 8, (s, t, i) -> { if (i < 4) { wave(s, 2 + i, ParticleTypes.SMOKE); for (LivingEntity e : foes(s, s.position(), 5 + i)) { hit(s, e, 1.5, 0); weak(e, 100); Dread.add(e, 6, s); } sfx(s, SoundEvents.WITCH_CELEBRATE, .5f + i * .25f); } else { close(s, t); for (LivingEntity e : cone(s, 4.5, 60)) hit(s, e, 7, .8); voice(s); } }));
            case "abaddon" -> List.of( // 翼の影が敵を追い越し、真上から踏み下りる
                prey("shadow_of_wings", 48, at(10, 26, 37), 14, (s, t, i) -> { if (i == 0) { slow(t, 24, 4); hit(s, t, 1, 0); fx(s, ParticleTypes.LARGE_SMOKE, t.position(), 24, 1); sfx(s, SoundEvents.ENDER_DRAGON_FLAP, .5f); } else if (i == 1) { teleport(s, around(t, .5, 0), t); ring(s, t.position(), 3.2, 8, .3); dust(s, 40); sfx(s, SoundEvents.GENERIC_EXPLODE, .6f); } else { hit(s, t, 5, .4); effect(t, MobEffects.POISON, 80, 0); sfx(s, SoundEvents.BEE_STING, .5f); } }));
            case "doorwalker" -> List.of( // 鍵の閉まる音が三つ。逃げ場が無くなると、扉ごと倒れてくる
                prey("locks_behind_you", 48, at(8, 16, 24, 37), 9, (s, t, i) -> { if (i < 3) { slow(t, 20, 2 + i * 3); terror(s, t, 40); hit(s, t, 1, 0); fx(s, ParticleTypes.CRIT, behind(t, .6).add(0, 1, 0), 8, .2); sfx(s, SoundEvents.IRON_TRAPDOOR_CLOSE, .6f - i * .1f); } else { close(s, t); for (LivingEntity e : foes(s, ahead(s, 1.4), 2.4)) { hit(s, e, 10, 0); pinned(e, 20); } dust(s, 24); sfx(s, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .5f); } }));
            case "pale_hound" -> List.of( // 白い息が首筋にかかる。二度目は、もっと近い
                prey("breath_on_your_neck", 46, at(12, 23, 34), 14, (s, t, i) -> { if (i < 2) { teleport(s, behind(t, 1 - i * .5), t); slow(t, 16, 3); t.setTicksFrozen(Math.min(300, t.getTicksFrozen() + 100)); hit(s, t, 1, 0); fx(s, ParticleTypes.SNOWFLAKE, mid(t).add(0, .5, 0), 16, .2); sfx(s, SoundEvents.WOLF_PANT, .4f); } else { hit(s, t, 11, .4); bleed(t, true); blood(s, t, 14); sfx(s, SoundEvents.WOLF_GROWL, .5f); } }));
            case "smiler" -> List.of( // 笑った口だけが床を滑ってくる。足元で、立ち上がる
                prey("smile_on_the_floor", 46, at(12, 23, 34), 14, (s, t, i) -> { if (i == 0) { blind(t, 50); slow(t, 30, 4); hit(s, t, 1, 0); fx(s, ParticleTypes.SQUID_INK, s.position(), 24, .5); sfx(s, SoundEvents.CANDLE_EXTINGUISH, .4f); } else if (i == 1) { teleport(s, around(t, .8, 0), t); lookAt(t, s); hit(s, t, 4, 0); sfx(s, SoundEvents.WARDEN_HEARTBEAT, .6f); } else scare(s, t, 8, ParticleTypes.SQUID_INK); }));
            case "hound" -> List.of( // 周りを駆け回り、怯えた群れを一か所へ追い込む
                prey("round_them_up", 46, at(8, 16, 24, 35), 14, (s, t, i) -> { if (i < 3) { teleport(s, around(t, 2.6, 120 * i), t); for (LivingEntity e : foes(s, t.position(), 9)) { if (e != t && light(e)) { e.setDeltaMovement(dir(e, t).scale(Math.min(.8, e.distanceTo(t) * .2)).add(0, .15, 0)); e.hurtMarked = true; } hit(s, e, 1, 0); } } else { teleport(s, around(t, 1, 0), t); for (LivingEntity e : foes(s, t.position(), 3)) { hit(s, e, 8, .5); bleed(e, false); } } sfx(s, SoundEvents.WOLF_GROWL, .5f + i * .1f); }));
            case "skin_stealer" -> List.of( // 脱いだ皮を頭からかぶせ、見えないまま殴る
                prey("skin_over_your_head", 46, at(10, 19, 27, 36), 9, (s, t, i) -> { close(s, t); if (i == 0) { blind(t, 90); slow(t, 36, 4); hit(s, t, 1, 0); sfx(s, SoundEvents.SHEEP_SHEAR, .4f); } else { hit(s, t, i == 3 ? 6 : 3.5, i == 3 ? .9 : 0); fx(s, ParticleTypes.CRIT, mid(t), 8, .3); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f + i * .08f); } }));
            case "partygoer" -> List.of( // 帰ろうとする客の頭を押さえ、ケーキに沈める
                prey("cake_to_the_face", 44, at(10, 20, 32), 9, (s, t, i) -> { close(s, t); if (i == 0) { pinned(t, 28); hit(s, t, 1, 0); fx(s, ParticleTypes.FIREWORK, mid(t).add(0, 1, 0), 14, .2); sfx(s, SoundEvents.FIREWORK_ROCKET_TWINKLE, .8f); } else if (i == 1) { hit(s, t, 1, 0); voice(s); } else { hit(s, t, 11, 0); blind(t, 60); fx(s, new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.CAKE)), t.getEyePosition(), 30, .3); sfx(s, SoundEvents.HONEY_BLOCK_BREAK, .6f); } }));
            case "faceling" -> List.of( // 怯えた者を整列させ、順番に判を押す
                prey("stand_in_line", 48, at(10, 19, 28, 38), 9, (s, t, i) -> { if (i == 0) for (LivingEntity e : foes(s, t.position(), 7)) { slow(e, 36, 9); weak(e, 60); hit(s, e, 1, 0); } else { LivingEntity e = nth(s, t, 7, i - 1); close(s, e); face(s, e); hit(s, e, i == 3 ? 7 : 4, i == 3 ? .6 : 0); } sfx(s, i == 0 ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.BOOK_PUT, .5f); }));
            case "clump" -> List.of( // 手から手へ渡され、どこへも逃げられない
                prey("passed_around", 46, at(8, 14, 20, 26, 36), 9, (s, t, i) -> { close(s, t); if (i < 4) { slow(t, 10, 3); if (light(t)) { t.setDeltaMovement(facing(s).yRot(i % 2 == 0 ? 1.5f : -1.5f).scale(.32).add(0, .12, 0)); t.hurtMarked = true; } } hit(s, t, i == 4 ? 7 : 2, i == 4 ? .9 : 0); sfx(s, SoundEvents.SLIME_ATTACK, .5f + i * .08f); }));
            case "confusing_dweller" -> List.of( // 逃げているつもりの敵が、いつの間にか向かって来ている
                prey("turned_around", 46, at(8, 16, 24, 36), 14, (s, t, i) -> { if (i < 3) { effect(t, MobEffects.CONFUSION, 80, 0); lookAt(t, s); pull(s, t, .22); hit(s, t, 1.5, 0); fx(s, ParticleTypes.LARGE_SMOKE, mid(t), 8, .3); sfx(s, SoundEvents.ENDERMAN_STARE, .4f + i * .2f); } else { close(s, t); hit(s, t, 9, 1); sfx(s, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .5f); } }));
            case "howler" -> List.of( // 吠えると、居ないはずの方角からも返事が来る
                prey("howl_answered", 50, at(10, 20, 30, 41), 12, (s, t, i) -> { if (i == 0) { voice(s); wave(s, 3, ParticleTypes.SOUL); for (LivingEntity e : foes(s, t.position(), 8)) { slow(e, 30, 3); hit(s, e, 1, 0); } } else if (i < 3) { Vec3 p = around(t, 3, i * 120); fx(s, ParticleTypes.SOUL, p.add(0, 1, 0), 24, .5); for (LivingEntity e : foes(s, p, 4.6)) { hit(s, e, 3, 0); weak(e, 80); } echo(s, p, .6f + i * .2f); } else { teleport(s, around(t, 1.3, 0), t); hit(s, t, 8, .9); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f); } }));
            case "banshee" -> List.of( // すすり泣きながら銀の髪を梳く。梳き終わると、髪が襲う
                prey("silver_comb", 50, at(10, 20, 30, 41), 8, (s, t, i) -> { if (i < 3) { slow(t, 16, 4); hit(s, t, 1.5, 0); s.heal(1); Dread.add(t, 8, s); fx(s, ParticleTypes.SOUL, mid(s), 6, .3); sfx(s, SoundEvents.AMETHYST_BLOCK_CHIME, .5f + i * .15f); } else { close(s, t); for (LivingEntity e : cone(s, 5, 70)) hit(s, e, 9, .6); voice(s); } }));
            case "peeker" -> List.of( // 右から、左から、後ろから。どこを向いても覗いている
                prey("peek_from_every_side", 46, at(8, 16, 24, 36), 14, (s, t, i) -> { if (i < 3) { teleport(s, around(t, 1.6, new int[]{90, 270, 180}[i]), t); slow(t, 14, 4); hit(s, t, 1, 0); terror(s, t, 40); sfx(s, SoundEvents.LADDER_STEP, .4f + i * .1f); } else { teleport(s, around(t, 1.4, 0), t); lookAt(t, s); hit(s, t, 10, .9); sfx(s, SoundEvents.SKELETON_HURT, .5f); } }));
            case "scp_096" -> List.of( // 顔を隠す手を一本ずつ剥がし、自分の顔を見せる
                prey("look_at_my_face", 50, at(10, 20, 30, 40), 9, (s, t, i) -> { close(s, t); pinned(t, 14); if (i < 3) { hit(s, t, i == 0 ? 1 : 2.5, 0); weak(t, 100); lookAt(t, s); sfx(s, i == 0 ? SoundEvents.WARDEN_HEARTBEAT : SoundEvents.SKELETON_HURT, .5f); } else scare(s, t, 9, ParticleTypes.SMOKE); }));
            case "scp_049" -> List.of( // 「動かないで。すぐに済みます」
                prey("hold_still", 46, at(10, 22, 35), 9, (s, t, i) -> { close(s, t); if (i == 0) { pinned(t, 30); hit(s, t, 1, 0); sfx(s, SoundEvents.ARMOR_EQUIP_LEATHER, .5f); } else if (i == 1) { hit(s, t, 4, 0); effect(t, MobEffects.POISON, 80, 0); sfx(s, SoundEvents.BREWING_STAND_BREW, .7f); } else { hit(s, t, 8, .3); strip(t); fx(s, ParticleTypes.WITCH, mid(t).add(0, .5, 0), 16, .3); sfx(s, SoundEvents.SLIME_SQUISH, .5f); } }));
            case "scp_106" -> List.of( // 腐った足跡だけが近づいてくる。最後の一歩は、背後
                prey("only_footprints", 46, at(8, 16, 24, 35), 14, (s, t, i) -> { if (i < 3) { if (i == 0) effect(s, MobEffects.INVISIBILITY, 27, 0); fx(s, ParticleTypes.SQUID_INK, s.position().lerp(t.position(), .3 + i * .3).add(0, .1, 0), 14, .2); slow(t, 14, 1 + i * 2); hit(s, t, 1, 0); sfx(s, SoundEvents.FIRE_EXTINGUISH, .4f); } else { teleport(s, behind(t, .6), t); hit(s, t, 9, .4); effect(t, MobEffects.WITHER, 60, 0); sfx(s, SoundEvents.SLIME_ATTACK, .4f); } }));
            case "scp_939" -> List.of( // 前の方から人の声がする。歯は、真後ろにある
                prey("voice_ahead_teeth_behind", 44, at(10, 21, 32), 14, (s, t, i) -> { if (i == 0) { slow(t, 14, 5); hit(s, t, 1, 0); echo(s, around(t, 4, 0), 1.2f); } else { if (i == 1) teleport(s, behind(t, .5), t); hit(s, t, i == 1 ? 6 : 8, i == 1 ? 0 : .6); bleed(t, i == 2); blood(s, t, 10); sfx(s, SoundEvents.GENERIC_EAT, .5f); } }));
            case "rift_evil" -> List.of(NEXT_FRAME);
            case "rift_goat" -> List.of(NEXT_FRAME);
            case "rift_goat_evil" -> List.of(COME_BACK_HERE);
            case "rift_maebi" -> List.of(NEXT_FRAME);
            case "rift_goat_jester" -> List.of(ALL_AROUND_YOU);
            case "rift_jester" -> List.of(ALL_AROUND_YOU);
            case "rift_quad" -> List.of(ON_PAUSE);
            case "rift_quad_red" -> List.of(ON_PAUSE);
            case "rift_red_light" -> List.of(ON_PAUSE);
            case "rift_spotted" -> List.of(ON_PAUSE);
            case "rift_just_run" -> List.of(NEXT_FRAME);
            case "rift_screamer" -> List.of(COME_BACK_HERE);
            case "rift_hello" -> List.of(NEXT_FRAME);
            case "rift_shy_guy" -> List.of(NEXT_FRAME);
            case "rift_unknown" -> List.of(ALL_AROUND_YOU);
            case "rift_anxiety" -> List.of(NEXT_FRAME);
            case "rift_our_fun" -> List.of(ALL_AROUND_YOU);
            case "rift_tortura" -> List.of(COME_BACK_HERE);
            case "rift_like_life" -> List.of(ON_PAUSE);
            case "rift_light" -> List.of(ON_PAUSE);
            case "rift_watcher" -> List.of(ON_PAUSE);
            case "rift_luster" -> List.of(ALL_AROUND_YOU);
            case "rift_horns" -> List.of(ALL_AROUND_YOU);
            case "rift_climber" -> List.of(NEXT_FRAME);
            case "rift_goat_bad" -> List.of(COME_BACK_HERE);
            case "rift_real_2" -> List.of(ALL_AROUND_YOU);
            case "rift_boiled_case" -> List.of(ON_PAUSE);
            case "rift_boiled" -> List.of(COME_BACK_HERE);
            case "rift_creator" -> List.of(ALL_AROUND_YOU);
            case "rift_doctor" -> List.of(ALL_AROUND_YOU);
            case "rift_blood" -> List.of(COME_BACK_HERE);
            case "rift_yellow" -> List.of(ALL_AROUND_YOU);
            case "rift_locust" -> List.of(COME_BACK_HERE);
            case "rift_star_eye" -> List.of(ON_PAUSE);
            case "rift_blindfolded" -> List.of(COME_BACK_HERE);
            case "rift_wrapped" -> List.of(COME_BACK_HERE);
            case "rift_boy_bath" -> List.of(ALL_AROUND_YOU);
            case "rift_peeker" -> List.of(NEXT_FRAME);
            case "rift_observed" -> List.of(ON_PAUSE);
            case "rift_crack" -> List.of(NEXT_FRAME);
            case "rift_grin" -> List.of(ON_PAUSE);
            default -> List.of();
        };
    }
}
