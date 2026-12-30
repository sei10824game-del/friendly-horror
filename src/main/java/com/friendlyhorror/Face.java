package com.friendlyhorror;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Mth;

/** ジャンプスケアで顔が敵へ迫る型。顔は大きくしない。大きく見えるのは、一瞬で目の前まで来るから。
 *  型は実在の作品のジャンプスケアの動きを整理したもの。描画は {@link Client}、敵への作用は {@link Moves#jumpscare}。 */
enum Face {
    /** 首だけが伸びる */ STRETCH(false), /** 噛みついて、すぐ引っ込む */ SNAP(false), /** 一度身を引いてから突進 */ RUSH(true), /** 横から滑り込む */ SIDE(false),
    /** 上から逆さに下りる */ ABOVE(false), /** 足元から生えてくる */ BELOW(false), /** 音もなく目の前に居て、動かない */ STILL(true), /** 激しく震える */ SHAKE(true),
    /** 口を高速で開け閉めする */ CHOMP(true), /** 途中で止まって引き返し、油断させて反対側から */ FEINT(false), /** 振り向くと居る。ゆっくり首をかしげる */ TURN(true), /** 相手の方が引き寄せられる */ PULL(true), /** 高い所から腰を折り、ゆっくりのぞき込む */ BOW(true);

    static final int TICKS = 18;
    /** 体ごと迫るか、首だけが届くか。 */
    final boolean body;
    Face(boolean body) { this.body = body; }

    /** 首や体が元から長い、人の形をしていない怪物。首を伸ばすのはこの者たちだけで、ほかは体ごと迫る。tools/anims.py もここを読む。 */
    static final java.util.Set<Kind> NECKS = java.util.EnumSet.of(Kind.PARALLEL_STALKER, Kind.KUNEKUNE, Kind.KNELL, Kind.HAULER, Kind.TANGLE, Kind.HOUND, Kind.CLUMP, Kind.PEEKER, Kind.SCP_939,
        Kind.OMINEYE, Kind.VOID_STALKER, Kind.SOUL_WEAVER, Kind.MASKED_HUNTER, Kind.FALSE_HYDRA, Kind.DEATH_MAW, Kind.HOLLOWED, Kind.FORSAKEN,
        Kind.V_HORNED, Kind.V_TORMENTOR, Kind.V_GREAT_HORNED, Kind.V_DARKNESS, Kind.V_RUNNER, Kind.V_CAVE);

    private static final Map<String, Face> OF = new HashMap<>();
    private static void put(Face f, String ids) { for (String s : ids.split(" ")) OF.put(s, f); }
    static {
        put(STRETCH, "head_vice unhinged_face even_like_this spine_bend hat_cover knot horn_cradle finger_cage darkness_near wide_grin whose_face keening big_smile hung_by_the_neck look_down_the_neck red_face_in_the_dark worth_mounting");
        put(SNAP, "pin_down face_to_face headlock limb_fold hoof_pin hinge_crush carried_off wall_slam under_the_bulk barrel_in_the_mouth chewed_slowly bough_noose the_other_head");
        put(RUSH, "lights_out out_of_the_fog eat_the_light coat_wrap king_of_the_pit cold_den veil_wrap twitch_step teeth_rush run_if_you_like constrict one_eye_open two_white_eyes not_a_tree lantern_goes_out carried_to_the_horns grab_and_run horn_pecks");
        put(SIDE, "back_hug peekaboo window_visit cheek_to_cheek our_secret chorus_hug who_is_it peephole behind_the_corner join_the_fun ear_to_your_heart eyes_in_the_bark coil_and_two_faces just_peeking");
        put(BOW, "sky_face up_to_the_brim boot_on_the_chest over_the_brim rises_from_the_ground found_you pale_face_lowers passed_from_hand_to_hand");
        put(ABOVE, "ceiling ceiling_snatch under_the_rim old_smile death_notice up_your_spine sky_goes_dark under_the_mask pinned_at_midnight bends_down_to_you");
        put(BELOW, "floor_grab stone_burial dig_under floor_of_glass hands_of_the_pit pocket_dimension from_the_ledge hand_forest smile_on_the_floor hole_too_small not_solid_ground stay_with_me its_head_falls_off");
        put(STILL, "white_out wrong_smile quiet_hands fist_prison stare_lock hollow_hug smile_hold measure_the_smile eye_level do_not_blink no_face_left operation gaze only_watching stare_down porthole snap_stare held_to_the_eye lifted_by_the_vines fingers_over_mouth fingers_close_like_a_cage takes_off_the_mask");
        put(SHAKE, "throat crash_screen you_understood shrine_bind crush_hug horn_lock tight_hug bell_cage rib_cage four_times_wide you_saw_my_face three_red_eyes look_at_my_face on_every_channel no_eyes_needed closing_ribs made_into_a_tree scream_in_your_face the_mask_comes_off");
        put(CHOMP, "swallow hungry_maw mud_pin fold_inside inside_the_booth smother teeth_at_center giant_bite lifted_to_the_mouth belly_teeth tug_between_heads bitten_and_smiled_at grab_lift_chew three_mouths the_last_shape");
        put(FEINT, "countdown overlap rollback same_shape curtain_call party_hug who_is_missing dragged_to_the_cabin nobody_came_to_find_me");
        put(TURN, "under_heel you_are_next turn_around forced_waltz say_it_again try_it_on circling someone_you_know behind_the_sign hung_on_the_claw sing_you_empty look_behind");
        put(PULL, "wire_choke fog_noose leg_snatch clapper_noose tail_impale pulled_inside drag_by_ankle slow_crush shoe_sized into_the_gateway woven_in dragged_under whiskers_like_ropes dragged_round_the_corner pulled_through combined_to_survive");
    }
    static boolean has(String attack) { return OF.containsKey(attack); }
    /** 種類を問わない技は種類ごとに別の型にし、その種類の他の技とも重ならないようにする。 */
    static Face of(Kind k, String attack) {
        Face f = OF.get(attack);
        for (int i = k.ordinal(); f == null; i++) { Face g = values()[i % values().length]; if (k.attacks.stream().noneMatch(a -> OF.get(a.id()) == g)) f = g; }
        return f;
    }

    private static float in(float x, float a, float b) { float t = Mth.clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); }
    /** x=始まってからのtick。{届き具合(1で鼻先), 横, 上, 傾き度, 口の開き度}。横と上は敵の目からのずれ(ブロック)。 */
    float[] at(float x) {
        float go = in(x, 0, 1.5f), out = 1 - in(x, 12, 17);
        return switch (this) {
            case STRETCH -> new float[]{go * out, 0, 0, 5 * Mth.sin(x * 2.6f), 30};
            case SNAP -> new float[]{in(x, 0, 1) * (1 - in(x, 5, 7)), 0, 0, 0, x < 5 ? 45 * Math.abs(Mth.sin(x * 1.5f)) : 0};
            case RUSH -> new float[]{x < 2 ? -.3f * in(x, 0, 2) : (-.3f + 1.3f * in(x, 2, 3.2f)) * out, 0, 0, 0, 36};
            case SIDE -> new float[]{go * out, 1 - in(x, 4, 5.5f), 0, 40 * (1 - in(x, 4, 5.5f)), 10};
            case ABOVE -> new float[]{go * out, 0, 1.2f * (1 - in(x, 1, 3)), 180 * in(x, 0, 1), 26};
            case BELOW -> new float[]{go * out, 0, -1.4f * (1 - in(x, 1.5f, 3.5f)), 0, 30};
            case STILL -> new float[]{x < 14 ? Math.min(1, x * 2) : 1 - in(x, 14, 15), 0, 0, 0, 0};
            case SHAKE -> new float[]{go * out, .07f * Mth.sin(x * 5.1f), .06f * Mth.sin(x * 6.7f), 16 * Mth.sin(x * 4.3f), 34};
            case CHOMP -> new float[]{go * out, 0, .05f * Mth.sin(x * 3.8f), 0, 50 * Math.abs(Mth.sin(x * 1.9f))};
            case FEINT -> new float[]{x < 6.5f ? .5f * in(x, 0, 1.5f) * (1 - .9f * in(x, 3.5f, 5.5f)) : (.05f + .95f * in(x, 6.5f, 7.8f)) * (1 - in(x, 14, 18)), x < 6.5f ? .8f : -.8f * (1 - in(x, 7, 8.5f)), 0, x < 6.5f ? 0 : 12 * Mth.sin(x * 3), x < 6.5f ? 0 : 36};
            case TURN -> new float[]{go * out, 0, 0, 55 * in(x, 3, 11), 0};
            case BOW -> new float[]{go * out, 0, .9f * (1 - in(x, 1, 7)), 14 * in(x, 7, 10), 16};
            case PULL -> new float[]{in(x, 0, 4) * out, 0, 0, 8 * Mth.sin(x * 2), 40 * in(x, 2, 5)};
        };
    }
}
