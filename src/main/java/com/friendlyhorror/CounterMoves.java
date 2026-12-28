package com.friendlyhorror;

import static com.friendlyhorror.ExtraMoves.at;
import static com.friendlyhorror.Moves.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** キャラごとの反撃技。敵に攻撃された直後だけ出る。1打目で相手の攻撃をいなし、残りで仕返しする。 */
final class CounterMoves {
    private CounterMoves() {}
    static final Set<String> IDS = new HashSet<>();

    private static Attack riposte(String id, int len, int[] hits, Attack.Act act) {
        IDS.add(id);
        return new Attack(id, len, hits, 0, 24, 140, 9, HorrorAlly::stung, (s, t, i) -> {
            if (i > 0 && s.distanceTo(t) > 9) return; // 逃げ切られた
            act.run(s, t, i);
            if (i == 0 && s.distanceTo(t) > 3) teleport(s, around(t, 1.4, 0), t); // 遠くから撃たれても、仕返しの届く所まで来る
        });
    }
    private static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * .55, 0); }
    /** 自分を中心にした衝撃。 */
    private static void burst(HorrorAlly s, double r, double dmg, double kb) { for (LivingEntity e : foes(s, s.position(), r)) hit(s, e, dmg, kb); }

    // --- The Parallel Stalker から借りる怪物が、性質に合わせて1つずつ持つ ---
    private static final Attack
        THIN_AIR = riposte("thin_air", 34, at(6, 16, 26), (s, t, i) -> { if (i == 0) { slow(t, 20, 4); sfx(s, SoundEvents.ENDERMAN_TELEPORT, .5f); } else { if (i == 1) teleport(s, behind(t, .9), t); hit(s, t, i == 1 ? 4 : 8, i == 1 ? 0 : .7); fx(s, ParticleTypes.SWEEP_ATTACK, mid(t), 2, .3); } }),
        SHATTER = riposte("shatter", 38, at(6, 14, 20, 30), (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.SQUID_INK, mid(s), 40, .5); sfx(s, SoundEvents.GLASS_BREAK, .5f); blind(t, 30); } else { teleport(s, around(t, 1.3, 120 * i), t); hit(s, t, i == 3 ? 7 : 3, i == 3 ? .7 : 0); sfx(s, SoundEvents.GLASS_PLACE, .6f); } }),
        GLARE_BACK = riposte("glare_back", 38, at(8, 18, 30), (s, t, i) -> { if (i < 2) { pinned(t, 14); lookAt(t, s); terror(s, t, 40); hit(s, t, 2, 0); sfx(s, SoundEvents.ENDERMAN_STARE, .5f + i * .3f); } else hit(s, t, 9, .9); }),
        INK_BURST = riposte("ink_burst", 34, at(6, 14, 26), (s, t, i) -> { double r = 2.5 + i; wave(s, r, ParticleTypes.SQUID_INK); for (LivingEntity e : foes(s, s.position(), r)) { hit(s, e, i == 2 ? 6 : 3, i == 2 ? 1 : 0); blind(e, 40); slow(e, 40, 2); } sfx(s, SoundEvents.SQUID_SQUIRT, .5f + i * .1f); });

    static List<Attack> of(String id) {
        return switch (id) {
            case "herobrine" -> List.of( // 殴られたのは煙だけ。本人はもう背後に居る
                riposte("behind_the_smoke", 38, at(6, 14, 20, 28), (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.LARGE_SMOKE, mid(s), 40, .4); teleport(s, behind(t, 1), t); sfx(s, SoundEvents.ENDERMAN_TELEPORT, .5f); } else { hit(s, t, i == 3 ? 6 : 3, i == 3 ? 1.1 : 0); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f + i * .1f); } }));
            case "entity_303" -> List.of( // 受けた傷を取り消し、相手へ書き込む
                riposte("undo", 36, at(8, 18, 27), (s, t, i) -> { fx(s, ParticleTypes.ELECTRIC_SPARK, i == 0 ? mid(s) : mid(t), 24, .4); sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), 1.6f - i * .5f); if (i == 0) { s.heal(4); slow(t, 20, 9); } else { hit(s, t, i == 1 ? 4 : 8, i == 1 ? 0 : .8); strip(t); } }));
            case "null_entity" -> List.of( // そこには何も無かった。攻撃は空を切り、影が足元から掴む
                riposte("nothing_there", 38, at(8, 18, 29), (s, t, i) -> { if (i == 0) { effect(s, MobEffects.INVISIBILITY, 9, 0); blind(t, 30); sfx(s, SoundEvents.WARDEN_HEARTBEAT, .5f); } else if (i == 1) { slow(t, 20, 9); hit(s, t, 3, 0); fx(s, ParticleTypes.SQUID_INK, t.position(), 24, .5); } else { teleport(s, behind(t, .8), t); hit(s, t, 9, .6); } }));
            case "steve_dweller" -> List.of( // 殴った手に噛みつき、離さない
                riposte("bite_the_hand", 40, at(6, 14, 21, 30), (s, t, i) -> { if (i == 0) { pull(s, t, .25); weak(t, 120); } hit(s, t, i == 3 ? 5 : 3, i == 3 ? .8 : 0); if (i > 0) { bleed(t, false); blood(s, t, 8); } sfx(s, SoundEvents.GENERIC_EAT, .5f); }));
            case "green_steve" -> List.of( // 叩かれた火薬のように、短く膨らんで弾ける
                riposte("short_fuse", 38, at(6, 14, 26), (s, t, i) -> { if (i < 2) { sfx(s, SoundEvents.CREEPER_PRIMED, .8f + i * .4f); slow(t, 14, 3); hit(s, t, 1, 0); } else { burst(s, 4, 10, 1.3); fx(s, ParticleTypes.EXPLOSION, mid(s), 4, .6); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.3f); } }));
            case "giant_alex" -> List.of( // うるさい虫を払い、両手で叩きつぶす
                riposte("like_a_fly", 40, at(10, 28), (s, t, i) -> { if (i == 0) for (LivingEntity e : cone(s, 5, 80)) { hit(s, e, 4, .4); slow(e, 30, 3); } else { hit(s, t, 9, 0); pinned(t, 20); fx(s, ParticleTypes.POOF, mid(t), 16, .4); } sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f + i * .2f); }));
            case "white_enderman" -> List.of( // 殴った瞬間に立ち位置が入れ替わり、背中を見せている
                riposte("wrong_place", 34, at(6, 15, 25), (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.PORTAL, mid(s), 40, .5); teleport(s, behind(t, 1.4), t); effect(t, MobEffects.CONFUSION, 60, 0); slow(t, 20, 4); sfx(s, SoundEvents.ENDERMAN_TELEPORT, 1.2f); } else hit(s, t, i == 1 ? 4 : 8, i == 1 ? 0 : 1); }));
            case "cave_dweller" -> List.of( // 腹ばいに落ちて股の下をくぐり、足首を裂く
                riposte("under_your_feet", 38, at(6, 14, 20, 28), (s, t, i) -> { if (i == 0) { dust(s, 16); push(s, dir(s, t).scale(.7)); } else { if (i == 1) teleport(s, behind(t, .6), t); hit(s, t, i == 3 ? 6 : 3, 0); slow(t, 80, 2); } sfx(s, SoundEvents.MUD_STEP, .6f); }));
            case "goatman" -> List.of( // 頭を下げて角で受け、そのまますくい上げる
                riposte("bowed_head", 38, at(8, 18, 28), (s, t, i) -> { if (i == 0) { effect(s, MobEffects.DAMAGE_RESISTANCE, 20, 0); hit(s, t, 2, 0); } else if (i == 1) { hit(s, t, 5, 0); toss(t, .6); } else { push(s, dir(s, t).scale(.8)); hit(s, t, 6, 1.4); } sfx(s, SoundEvents.GOAT_RAM_IMPACT, .7f); }));
            case "fog_man" -> List.of( // 斬られた体は霧に散り、相手を包んでから固まる
                riposte("hole_in_the_fog", 42, at(8, 20, 32), (s, t, i) -> { fx(s, ParticleTypes.CLOUD, i == 0 ? mid(s) : mid(t), 40, .8); if (i == 0) { effect(s, MobEffects.INVISIBILITY, 11, 0); slow(t, 26, 4); } else if (i == 1) { teleport(s, around(t, .9, 150), t); hit(s, t, 4, 0); blind(t, 40); } else hit(s, t, 8, .6); sfx(s, SoundEvents.PHANTOM_FLAP, .5f); }));
            case "verity" -> List.of( // 「どうして?」 泣き声だけで空気が震える
                riposte("that_hurt", 38, at(8, 18, 29), (s, t, i) -> { wave(s, 1.5 + i, ParticleTypes.NOTE); for (LivingEntity e : foes(s, s.position(), 3 + i)) { hit(s, e, i == 2 ? 5 : 2, i == 2 ? .9 : 0); weak(e, 100); } sfx(s, SoundEvents.ALLAY_HURT, 1.2f - i * .4f); }));
            case "verity_demon" -> List.of( // 腕を振り払い、息も継がせず裂く
                riposte("now_you_did_it", 40, at(6, 12, 17, 22, 31), (s, t, i) -> { if (i == 0) weak(t, 80); hit(s, t, i == 4 ? 5 : 2, i == 4 ? 1 : 0); fx(s, ParticleTypes.SWEEP_ATTACK, mid(t), 1, .3); sfx(s, SoundEvents.WARDEN_ATTACK_IMPACT, .7f + i * .08f); }));
            case "parallel_stalker" -> List.of( // 紙のように横を向いて避け、そのふちで斬る
                riposte("paper_thin", 34, at(7, 16, 25), (s, t, i) -> { if (i == 0) sfx(s, SoundEvents.BOOK_PAGE_TURN, .5f); else { if (i == 2) teleport(s, behind(t, .8), t); hit(s, t, i == 1 ? 5 : 7, i == 1 ? 0 : .6); bleed(t, false); fx(s, ParticleTypes.SWEEP_ATTACK, mid(t), 2, .2); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, 1.6f); } }));
            case "kuchisake" -> List.of( // ハサミの刃で受け、武器を持つ手から切り返す
                riposte("snip_the_strike", 34, at(6, 13, 23), (s, t, i) -> { sfx(s, i == 0 ? SoundEvents.SHIELD_BLOCK : SoundEvents.SHEEP_SHEAR, 1.3f - i * .3f); fx(s, ParticleTypes.CRIT, i == 0 ? mid(s) : mid(t), 10, .3); if (i == 0) weak(t, 100); else { hit(s, t, i == 1 ? 5 : 7, i == 1 ? 0 : .6); bleed(t, false); } }));
            case "teketeke" -> List.of( // 地面に伏せて空振りさせ、肘で回り込んで刈る
                riposte("under_the_swing", 38, at(6, 13, 20, 29), (s, t, i) -> { if (i == 0) sfx(s, SoundEvents.WOOD_HIT, .5f); else { teleport(s, around(t, 1.2, 90 * i), t); hit(s, t, i == 3 ? 6 : 3, 0); slow(t, 60, 2); sfx(s, SoundEvents.WOOD_HIT, .7f + i * .2f); } }));
            case "hachishaku" -> List.of( // ずっと上から、ゆっくり見下ろす。それから払いのける
                riposte("look_down", 42, at(10, 22, 32), (s, t, i) -> { if (i < 2) { pinned(t, 16); lookAt(t, s); hit(s, t, 2, 0); t.setTicksFrozen(Math.min(300, t.getTicksFrozen() + 90)); fx(s, ParticleTypes.SNOWFLAKE, mid(t), 14, .4); voice(s); } else { hit(s, t, 9, 1.5); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f); } }));
            case "kunekune" -> List.of( // 骨の無い体が打撃に沿って曲がり、反動で打ち返す
                riposte("boneless", 38, at(6, 14, 21, 28), (s, t, i) -> { if (i == 0) sfx(s, SoundEvents.SLIME_SQUISH, .5f); else { for (LivingEntity e : foes(s, s.position(), 3.4)) { hit(s, e, i == 3 ? 6 : 3, i == 3 ? 1 : 0); if (i == 3) madness(s, e, 60); } sfx(s, SoundEvents.PHANTOM_FLAP, .8f + i * .2f); } }));
            case "knell" -> List.of( // 鐘を打てば、鳴る。打った者から順に膝をつく
                riposte("struck_bell", 42, at(4, 16, 28), (s, t, i) -> { double r = 3.5 + i * 1.5; wave(s, r, ParticleTypes.NOTE); for (LivingEntity e : foes(s, s.position(), r)) { hit(s, e, i == 2 ? 6 : 3, i == 2 ? .8 : 0); slow(e, 40, 3); } sfx(s, SoundEvents.BELL_BLOCK, .7f - i * .12f); }));
            case "hauler" -> List.of( // 殴られても、へこみもしない。両腕を順に落とす
                riposte("dents_nothing", 42, at(5, 17, 30), (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.CRIT, mid(s), 24, .6); sfx(s, SoundEvents.SHIELD_BLOCK, .5f); hit(s, t, 2, 0); } else { ring(s, ahead(s, 1.8), 3.2, i == 1 ? 5 : 8, i == 1 ? .2 : 1); dust(s, 30); sfx(s, SoundEvents.ANVIL_LAND, .5f - i * .05f); } }));
            case "pickett" -> List.of( // 叩かれた木っ端が、笑い声と一緒に飛び散る
                riposte("splinter_laugh", 38, at(4, 14, 25), (s, t, i) -> { if (i < 2) { burst(s, 3.2 + i, 3, 0); for (LivingEntity e : foes(s, s.position(), 3.2 + i)) bleed(e, false); fx(s, ParticleTypes.CRIT, mid(s), 36, 1); sfx(s, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.2f); } else { hit(s, t, 9, .9); dust(s, 20); sfx(s, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .4f); } }));
            case "tangle" -> List.of( // 線を1本切ると、切れた端が暴れる
                riposte("cut_one_wire", 38, at(4, 12, 20, 29), (s, t, i) -> { fx(s, ParticleTypes.ELECTRIC_SPARK, mid(s), 20, .7); if (i == 0) { hit(s, t, 2, 0); slow(t, 26, 5); } else burst(s, 3.6, i == 3 ? 7 : 3, i == 3 ? .8 : 0); sfx(s, i == 0 ? SoundEvents.LEASH_KNOT_BREAK : SoundEvents.REDSTONE_TORCH_BURNOUT, .5f + i * .2f); }));
            case "true_form" -> List.of( // 虫に刺されたので、払う。それから見下ろす
                riposte("you_are_an_ant", 46, at(6, 21, 33), (s, t, i) -> { if (i == 0) { hit(s, t, 2, 0); pinned(t, 16); terror(s, t, 60); } else for (LivingEntity e : foes(s, t.position(), 3.4)) { hit(s, e, i == 1 ? 5 : 8, i == 1 ? 0 : 1.6); if (i == 2) toss(e, .6); } dust(s, 40); sfx(s, SoundEvents.GENERIC_EXPLODE, .7f - i * .12f); }));
            case "midnight_lurker" -> List.of( // 殴られても死なず、ひるんだふりから衝撃を返す
                riposte("only_stunned", 42, at(6, 18, 30), (s, t, i) -> { if (i == 0) { hit(s, t, 2, 0); slow(t, 24, 6); sfx(s, SoundEvents.WARDEN_HEARTBEAT, .5f); } else if (i == 1) { wave(s, 3, ParticleTypes.SQUID_INK); burst(s, 4, 4, .2); sfx(s, SoundEvents.WARDEN_SONIC_BOOM, .7f); } else { hit(s, t, 9, .8); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .4f); } }));
            case "omineye" -> List.of( // ゆっくり、まばたきをする。開いた時には怒っている
                riposte("slow_blink", 44, at(8, 20, 32), (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); blind(t, 30); sfx(s, SoundEvents.WARDEN_HEARTBEAT, .4f); } else if (i == 1) { lookAt(t, s); pinned(t, 14); hit(s, t, 3, 0); fx(s, ParticleTypes.ENCHANTED_HIT, mid(t), 20, .4); sfx(s, SoundEvents.ELDER_GUARDIAN_CURSE, 1.3f); } else { burst(s, 3.6, 9, 1.3); dust(s, 40); sfx(s, SoundEvents.ANVIL_LAND, .5f); } }));
            case "obfuscated" -> List.of( // 振りかぶる音が、もう聞こえていた
                riposte("heard_you_swing", 36, at(5, 14, 24), (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.SQUID_INK, mid(s), 24, .4); hit(s, t, 1, 0); sfx(s, SoundEvents.SCULK_CLICKING, 1); } else { if (i == 1) teleport(s, around(t, 1.1, 100), t); hit(s, t, i == 1 ? 4 : 8, i == 1 ? 0 : .6); bleed(t, false); sfx(s, SoundEvents.SHEEP_SHEAR, .5f); } }));
            case "void_stalker" -> List.of( // 傷口から闇が流れ出し、閉じる
                riposte("the_dark_closes", 40, at(6, 17, 28), (s, t, i) -> { fx(s, ParticleTypes.SQUID_INK, mid(s), 40, 1.2); if (i == 0) { hit(s, t, 2, 0); for (LivingEntity e : foes(s, s.position(), 6)) blind(e, 50); s.heal(3); } else hit(s, t, i == 1 ? 4 : 8, i == 1 ? 0 : .7); sfx(s, i == 0 ? SoundEvents.CANDLE_EXTINGUISH : SoundEvents.PLAYER_ATTACK_SWEEP, .4f); }));
            case "soul_weaver" -> List.of( // 殴った手に、もう糸が結ばれている
                riposte("bound_to_me", 42, at(6, 16, 24, 33), (s, t, i) -> { for (int k = 1; k < 7; k++) fx(s, ParticleTypes.SOUL, mid(s).lerp(mid(t), k / 6.), 2, .04); slow(t, 14, 6); hit(s, t, i == 3 ? 8 : 2, 0); if (i > 0 && i < 3) pull(s, t, .8); sfx(s, SoundEvents.LEASH_KNOT_PLACE, .4f + i * .2f); }));
            case "masked_hunter" -> List.of( // 刺さった武器を抜き、投げ返す
                riposte("returned_with_thanks", 40, at(6, 17, 28), (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); fx(s, ParticleTypes.CRIT, mid(s), 14, .4); sfx(s, SoundEvents.SHIELD_BLOCK, .6f); } else if (i == 1) { for (int k = 1; k < 7; k++) fx(s, ParticleTypes.CRIT, mid(s).lerp(mid(t), k / 6.), 2, .02); hit(s, t, 6, 0); bleed(t, true); sfx(s, SoundEvents.TRIDENT_THROW, 1.2f); } else { hit(s, t, 7, .8); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f); } }));
            case "false_hydra" -> List.of( // 誰を殴ったのか、殴った本人が忘れている
                riposte("you_never_hit_me", 46, at(8, 20, 33), (s, t, i) -> { if (i < 2) { if (t instanceof net.minecraft.world.entity.Mob m && light(m)) m.setTarget(null); effect(t, net.minecraft.world.effect.MobEffects.CONFUSION, 120, 0); slow(t, 20, 5); hit(s, t, 2, 0); fx(s, ParticleTypes.NOTE, mid(t).add(0, 1, 0), 8, .4); sfx(s, SoundEvents.NOTE_BLOCK_FLUTE.value(), .6f - i * .1f); } else { burst(s, 7, 8, 1); sfx(s, SoundEvents.PHANTOM_BITE, .3f); } }));
            case "maniac" -> List.of( // 銃身で受け、そのまま腹へ当てて引き金を引く
                riposte("point_blank", 36, at(5, 13, 24), (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); sfx(s, SoundEvents.SHIELD_BLOCK, .8f); fx(s, ParticleTypes.CRIT, mid(s), 14, .3); } else if (i == 1) { hit(s, t, 3, 0); slow(t, 16, 7); sfx(s, SoundEvents.LEVER_CLICK, 1.4f); } else { hit(s, t, 10, 1.6); fx(s, ParticleTypes.LARGE_SMOKE, mid(t), 20, .3); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.6f); } }));
            case "death_maw" -> List.of( // 殴った腕ごと、噛みついたまま離さない
                riposte("bit_the_hand", 40, at(5, 13, 21, 31), (s, t, i) -> { slow(t, 14, 7); hit(s, t, i == 3 ? 7 : 3, i == 3 ? .9 : 0); if (i == 0) bleed(t, false); fx(s, ParticleTypes.DAMAGE_INDICATOR, mid(t), 6, .3); sfx(s, SoundEvents.PHANTOM_BITE, .4f + i * .1f); }));
            case "hollowed" -> List.of( // 叩くと、空洞の音がする。中から何かが応える
                riposte("something_knocks_back", 44, at(6, 16, 23, 33), (s, t, i) -> { if (i < 3) { slow(t, 14, 5); hit(s, t, 1.5, 0); sfx(s, SoundEvents.NOTE_BLOCK_BASS.value(), .5f); fx(s, ParticleTypes.SOUL, mid(s), 10, .3); } else { burst(s, 4.6, 8, 1); wave(s, 4, ParticleTypes.SOUL); sfx(s, SoundEvents.WARDEN_SONIC_BOOM, .6f); } }));
            case "forsaken" -> List.of( // 腕で顔を覆って縮こまり、隙間から噛みつく
                riposte("cower_then_bite", 40, at(6, 20, 29), (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); fx(s, ParticleTypes.CRIT, mid(s), 16, .3); sfx(s, SoundEvents.SHIELD_BLOCK, .5f); s.heal(2); } else { hit(s, t, i == 1 ? 6 : 7, i == 1 ? 0 : .6); bleed(t, false); sfx(s, SoundEvents.PHANTOM_BITE, i == 1 ? .4f : .6f); } }));
            case "wood_shade" -> List.of( // 幹に刺さった刃は、抜けない
                riposte("stuck_in_the_trunk", 42, at(6, 18, 30), (s, t, i) -> { fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DARK_OAK_LOG.defaultBlockState()), mid(s), 24, .4); if (i == 0) { slow(t, 28, 8); weak(t, 60); hit(s, t, 2, 0); sfx(s, SoundEvents.WOOD_HIT, .4f); } else { hit(s, t, i == 1 ? 4 : 8, i == 1 ? 0 : 1); bleed(t, false); sfx(s, SoundEvents.AZALEA_LEAVES_BREAK, .5f); } }));
            case "showman" -> List.of( // 幕を閉じると中は空。客席の後ろから現れる
                riposte("empty_stage", 40, at(8, 20, 30), (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.POOF, mid(s), 30, .5); sfx(s, SoundEvents.WOOL_BREAK, .5f); slow(t, 20, 3); } else { if (i == 1) teleport(s, behind(t, 1), t); hit(s, t, i == 1 ? 4 : 8, i == 1 ? 0 : .9); fx(s, ParticleTypes.FIREWORK, mid(t), 10, .3); sfx(s, SoundEvents.WOOD_HIT, 1.2f); } }));
            case "borrowed_voice" -> List.of( // 殴った相手の声を、口という口から叫び返す
                riposte("your_own_scream", 40, at(8, 18, 29), (s, t, i) -> { for (LivingEntity e : cone(s, 4 + i, 60)) { hit(s, e, i == 2 ? 6 : 3, i == 2 ? 1.2 : 0); terror(s, e, 50); } fx(s, ParticleTypes.SONIC_BOOM, ahead(s, 1.6 + i).add(0, 1.4, 0), 1, 0); voice(s); }));
            case "abaddon" -> List.of( // 翼を盾にして受け、開くと同時に群れを放つ
                riposte("iron_wings", 42, at(6, 20, 30), (s, t, i) -> { if (i == 0) { effect(s, MobEffects.DAMAGE_RESISTANCE, 24, 1); hit(s, t, 1, .5); sfx(s, SoundEvents.SHIELD_BLOCK, .6f); } else { burst(s, 3.5 + i, i == 1 ? 5 : 6, i == 1 ? 1 : .3); for (LivingEntity e : foes(s, s.position(), 5)) effect(e, MobEffects.POISON, 60, 0); fx(s, ParticleTypes.CRIT, mid(s), 40, 1.4); sfx(s, SoundEvents.BEE_LOOP_AGGRESSIVE, .6f); } }));
            case "doorwalker" -> List.of( // 扉を開けて攻撃を中へ通す。出口は、殴った本人の背中
                riposte("wrong_door", 40, at(6, 18, 29), (s, t, i) -> { if (i == 0) { sfx(s, SoundEvents.WOODEN_DOOR_OPEN, .5f); slow(t, 24, 3); } else if (i == 1) { fx(s, ParticleTypes.LARGE_SMOKE, behind(t, .4).add(0, 1.2, 0), 20, .3); hit(s, t, 6, 0); sfx(s, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .6f); } else { hit(s, t, 6, 1.2); sfx(s, SoundEvents.WOODEN_DOOR_CLOSE, .5f); } }));
            case "pale_hound" -> List.of( // 追い詰められた獣。背を丸めて唸り、三度噛む
                riposte("cornered", 40, at(8, 17, 23, 31), (s, t, i) -> { if (i == 0) { terror(s, t, 30); hit(s, t, 1, 0); voice(s); } else { push(s, dir(s, t).scale(.5)); hit(s, t, i == 3 ? 6 : 3, i == 3 ? .7 : 0); bleed(t, false); sfx(s, SoundEvents.WOLF_GROWL, .6f + i * .1f); } }));
            case "smiler" -> List.of( // 目も口も消えて真っ暗になる。次に灯るのは、鼻先
                riposte("lights_gone", 40, at(8, 22, 31), (s, t, i) -> { if (i == 0) { effect(s, MobEffects.INVISIBILITY, 13, 0); blind(t, 34); slow(t, 20, 3); fx(s, ParticleTypes.SQUID_INK, mid(s), 30, .5); sfx(s, SoundEvents.CANDLE_EXTINGUISH, .5f); } else { if (i == 1) { teleport(s, around(t, 1, 0), t); lookAt(t, s); terror(s, t, 50); } hit(s, t, i == 1 ? 5 : 7, i == 1 ? 0 : .8); sfx(s, SoundEvents.PHANTOM_BITE, .5f); } }));
            case "hound" -> List.of( // 倒れて動かなくなる。のぞき込んだ所へ跳びかかる
                riposte("play_dead", 42, at(8, 24, 32), (s, t, i) -> { if (i == 0) { sfx(s, SoundEvents.WOLF_WHINE, .5f); slow(t, 20, 2); } else { if (i == 1) leap(s, t, .3); hit(s, t, i == 1 ? 6 : 6, i == 1 ? 0 : .6); bleed(t, false); sfx(s, SoundEvents.WOLF_GROWL, .6f); } }));
            case "skin_stealer" -> List.of( // 斬られたのは脱いだ皮。中身は反対側に立っている
                riposte("shed_skin", 40, at(8, 19, 29), (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.CLOUD, mid(s), 14, .3); teleport(s, around(t, 1.4, 140), t); sfx(s, SoundEvents.SHEEP_SHEAR, .4f); } else { hit(s, t, i == 1 ? 5 : 7, i == 1 ? 0 : .6); bleed(t, false); } }));
            case "partygoer" -> List.of( // 風船の割れる音で耳をつぶし、笑ったまま殴る
                riposte("pop", 38, at(6, 17, 27), (s, t, i) -> { if (i == 0) { for (LivingEntity e : foes(s, s.position(), 5)) { hit(s, e, 2, .2); effect(e, MobEffects.CONFUSION, 80, 0); slow(e, 30, 3); } fx(s, ParticleTypes.FIREWORK, mid(s).add(0, 1.4, 0), 24, .2); sfx(s, SoundEvents.FIREWORK_ROCKET_BLAST, 1.4f); } else { hit(s, t, i == 1 ? 4 : 7, i == 1 ? 0 : 1); sfx(s, SoundEvents.SLIME_ATTACK, .7f); } }));
            case "faceling" -> List.of( // 会釈して空振りさせ、顔の無い頭をぶつける
                riposte("polite_bow", 36, at(8, 18, 27), (s, t, i) -> { if (i == 0) { slow(t, 20, 2); sfx(s, SoundEvents.ARMOR_EQUIP_LEATHER, .7f); } else { hit(s, t, i == 1 ? 6 : 6, i == 1 ? .2 : 1); if (i == 1) blind(t, 30); sfx(s, SoundEvents.PLAYER_ATTACK_CRIT, .6f); } }));
            case "clump" -> List.of( // 何本もの手が武器ごと受け止め、放り投げる
                riposte("too_many_hands", 42, at(8, 19, 31), (s, t, i) -> { if (i == 0) { pull(s, t, .25); pinned(t, 24); weak(t, 120); hit(s, t, 1, 0); } else if (i == 1) hit(s, t, 5, 0); else { hit(s, t, 6, 0); fling(s, t, 1.4, .4); } sfx(s, SoundEvents.SLIME_ATTACK, .5f + i * .1f); }));
            case "confusing_dweller" -> List.of( // 殴ったのは残像。どれが本物か分からない
                riposte("which_one", 42, at(6, 13, 20, 31), (s, t, i) -> { for (int k = 0; k < 3; k++) fx(s, ParticleTypes.LARGE_SMOKE, around(t, 2.4, k * 120 + i * 40).add(0, 1.4, 0), 10, .2); if (i < 3) { teleport(s, around(t, 2.4, 120 * i), t); effect(t, MobEffects.CONFUSION, 60, 0); hit(s, t, 1, 0); } else { teleport(s, behind(t, 1), t); hit(s, t, 9, .9); } sfx(s, SoundEvents.ENDERMAN_TELEPORT, .4f + i * .1f); }));
            case "howler" -> List.of( // 折れた喉で吠え、音で押し返してから踏み込む
                riposte("broken_howl", 42, at(8, 15, 22, 32), (s, t, i) -> { if (i < 3) { wave(s, 2 + i * 1.4, ParticleTypes.SOUL); for (LivingEntity e : foes(s, s.position(), 3.5 + i)) { hit(s, e, 2, .4); weak(e, 80); } if (i == 0) voice(s); } else { teleport(s, around(t, 1.4, 0), t); hit(s, t, 8, .8); } }));
            case "banshee" -> List.of( // 刃は布を通り抜ける。すれ違いざまに、胸へ手を入れる
                riposte("empty_shroud", 38, at(8, 18, 28), (s, t, i) -> { if (i == 0) { slow(t, 20, 3); sfx(s, SoundEvents.PHANTOM_FLAP, .6f); } else if (i == 1) { teleport(s, behind(t, .8), t); hit(s, t, 4, 0); fx(s, ParticleTypes.SOUL, mid(t), 12, .3); } else { hit(s, t, 7, .5); s.heal(3); terror(s, t, 60); voice(s); } }));
            case "peeker" -> List.of( // 長い腕で頭だけ高く逃げ、真上から落ちてくる
                riposte("out_of_reach", 40, at(8, 20, 30), (s, t, i) -> { if (i == 0) { slow(t, 20, 3); sfx(s, SoundEvents.LADDER_STEP, .5f); } else { if (i == 1) dust(s, 20); for (LivingEntity e : foes(s, ahead(s, 1.4), 2.6)) hit(s, e, i == 1 ? 6 : 6, i == 1 ? 0 : 1); sfx(s, SoundEvents.SKELETON_HURT, .5f); } }));
            case "scp_096" -> List.of( // 顔を覆って泣く。それが、止まれなくなる
                riposte("do_not_touch", 46, at(8, 18, 23, 28, 37), (s, t, i) -> { if (i == 0) { voice(s); terror(s, t, 40); hit(s, t, 1, 0); } else { hit(s, t, i == 4 ? 6 : 2.5, i == 4 ? 1.1 : 0); blood(s, t, 6); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f + i * .06f); } }));
            case "scp_049" -> List.of( // 手首を取り、脈をみる。「やはり、病だ」
                riposte("a_symptom", 44, at(8, 21, 33), (s, t, i) -> { if (i == 0) { pull(s, t, .2); pinned(t, 28); hit(s, t, 1, 0); sfx(s, SoundEvents.ARMOR_EQUIP_LEATHER, .5f); } else if (i == 1) { sfx(s, SoundEvents.WARDEN_HEARTBEAT, .7f); effect(t, MobEffects.WITHER, 60, 0); hit(s, t, 4, 0); } else { hit(s, t, 8, .4); weak(t, 200); slow(t, 80, 2); fx(s, ParticleTypes.SOUL, mid(t), 16, .4); } }));
            case "scp_106" -> List.of( // 斬られるまま床へ沈み、相手の足元から生えてくる
                riposte("sink_and_rise", 42, at(8, 22, 32), (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.SQUID_INK, s.position(), 30, .6); slow(t, 26, 4); sfx(s, SoundEvents.HONEY_BLOCK_SLIDE, .4f); } else { if (i == 1) { teleport(s, around(t, .8, 160), t); fx(s, ParticleTypes.SQUID_INK, t.position(), 30, .6); } hit(s, t, i == 1 ? 5 : 7, 0); effect(t, MobEffects.WITHER, 50, 0); sfx(s, SoundEvents.LAVA_EXTINGUISH, .5f); } }));
            case "scp_939" -> List.of( // 人の声で「いたい」と鳴く。気を取られた喉へ、口が開く
                riposte("mimic_pain", 40, at(8, 21, 30), (s, t, i) -> { if (i == 0) { sfx(s, SoundEvents.PLAYER_HURT, .8f); slow(t, 24, 3); effect(t, MobEffects.CONFUSION, 60, 0); } else { if (i == 1) push(s, dir(s, t).scale(.7)); hit(s, t, i == 1 ? 6 : 6, i == 1 ? 0 : .8); bleed(t, true); sfx(s, SoundEvents.RAVAGER_ATTACK, .8f); } }));

            case "rift_evil" -> List.of(THIN_AIR);
            case "rift_goat" -> List.of(THIN_AIR);
            case "rift_goat_evil" -> List.of(INK_BURST);
            case "rift_maebi" -> List.of(THIN_AIR);
            case "rift_goat_jester" -> List.of(SHATTER);
            case "rift_jester" -> List.of(SHATTER);
            case "rift_quad" -> List.of(GLARE_BACK);
            case "rift_quad_red" -> List.of(GLARE_BACK);
            case "rift_red_light" -> List.of(GLARE_BACK);
            case "rift_spotted" -> List.of(GLARE_BACK);
            case "rift_just_run" -> List.of(THIN_AIR);
            case "rift_screamer" -> List.of(INK_BURST);
            case "rift_hello" -> List.of(THIN_AIR);
            case "rift_shy_guy" -> List.of(THIN_AIR);
            case "rift_unknown" -> List.of(SHATTER);
            case "rift_anxiety" -> List.of(THIN_AIR);
            case "rift_our_fun" -> List.of(SHATTER);
            case "rift_tortura" -> List.of(INK_BURST);
            case "rift_like_life" -> List.of(GLARE_BACK);
            case "rift_light" -> List.of(GLARE_BACK);
            case "rift_watcher" -> List.of(GLARE_BACK);
            case "rift_luster" -> List.of(SHATTER);
            case "rift_horns" -> List.of(SHATTER);
            case "rift_climber" -> List.of(THIN_AIR);
            case "rift_goat_bad" -> List.of(INK_BURST);
            case "rift_real_2" -> List.of(SHATTER);
            case "rift_boiled_case" -> List.of(GLARE_BACK);
            case "rift_boiled" -> List.of(INK_BURST);
            case "rift_creator" -> List.of(SHATTER);
            case "rift_doctor" -> List.of(SHATTER);
            case "rift_blood" -> List.of(INK_BURST);
            case "rift_yellow" -> List.of(SHATTER);
            case "rift_locust" -> List.of(INK_BURST);
            case "rift_star_eye" -> List.of(GLARE_BACK);
            case "rift_blindfolded" -> List.of(INK_BURST);
            case "rift_wrapped" -> List.of(INK_BURST);
            case "rift_boy_bath" -> List.of(SHATTER);
            case "rift_peeker" -> List.of(THIN_AIR);
            case "rift_observed" -> List.of(GLARE_BACK);
            case "rift_crack" -> List.of(THIN_AIR);
            case "rift_grin" -> List.of(GLARE_BACK);
            default -> List.of();
        };
    }
}
