package com.friendlyhorror;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 技の小道具。ブロックの絵だけを出し、時間が来たら消す。当たり判定は無く、地形も変えない。 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID)
final class Props {
    private Props() {}
    private static final String TAG = "fh_prop";
    private record Live(Display.BlockDisplay e, Block b, long born, int in, int stay, Vec3 size, Vec3 from) {}
    private static final List<Live> LIVE = new ArrayList<>();

    /** at=底の中心, size=幅・高さ・奥行き, from=出て来る場所のずれ(自分から見て 左・上・前)。in tick で所定の位置へ来て、stay tick 留まる。その後、下から生えた物は引っ込み、上から来た物は砕ける。 */
    static void prop(HorrorAlly s, Block b, Vec3 at, Vec3 size, Vec3 from, int in, int stay) {
        Display.BlockDisplay e = EntityType.BLOCK_DISPLAY.create(s.level()); if (e == null) return;
        e.moveTo(at.x, at.y, at.z, s.getYRot(), 0); e.addTag(TAG); CompoundTag t = new CompoundTag(); t.put("block_state", NbtUtils.writeBlockState(b.defaultBlockState()));
        Live l = new Live(e, b, s.level().getGameTime(), in, stay, size, from); move(l, from, 0, t); s.level().addFreshEntity(e); LIVE.add(l);
    }
    private static void move(Live l, Vec3 off, int ticks, CompoundTag more) {
        CompoundTag t = l.e.saveWithoutId(new CompoundTag()); t.merge(more); Vec3 z = l.size;
        t.put("transformation", Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, new Transformation(new Vec3(off.x - z.x / 2, off.y, off.z - z.z / 2).toVector3f(), null, z.toVector3f(), null)).result().orElseThrow());
        t.putInt("interpolation_duration", ticks); t.putInt("start_interpolation", 0); l.e.load(t);
    }
    @SubscribeEvent static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) LIVE.removeIf(l -> {
            long x = l.e.level().getGameTime() - l.born, home = 1 + l.in + l.stay;
            if (x == 1) move(l, Vec3.ZERO, l.in, new CompoundTag()); else if (x == home && l.from.y <= 0) move(l, l.from, 5, new CompoundTag());
            else if (x == home) { // 上から来た物は、その場で砕ける
                Vec3 z = l.size; ((ServerLevel) l.e.level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, l.b.defaultBlockState()), l.e.getX(), l.e.getY() + z.y / 2, l.e.getZ(), 14, z.x / 3, z.y / 3, z.z / 3, .05); x = home + 6;
            }
            if (x <= home + 5 && !l.e.isRemoved()) return false;
            l.e.discard(); return true;
        });
    }
    /** 出している間に保存された物は、読み込まれても出さない。 */
    @SubscribeEvent static void join(EntityJoinLevelEvent e) { if (e.loadedFromDisk() && e.getEntity().getTags().contains(TAG)) e.setCanceled(true); }
}
