package com.gugas749.abysscore.api.vfx;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

// follow = entity id or -1; flag bits 0-15 are AbyssCore's, 16-29 free for custom effects
public record VfxSpec(ResourceLocation type, Vec3 pos, Vec3 dir, float scale, float extra,
                      int color, int color2, int duration, int follow, int flags, int seed) {
    public boolean has(int flag) {
        return (flags & flag) != 0;
    }

    public boolean is(VfxType builtIn) {
        return builtIn.id().equals(type);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(type);
        buf.writeDouble(pos.x);
        buf.writeDouble(pos.y);
        buf.writeDouble(pos.z);
        buf.writeFloat((float) dir.x);
        buf.writeFloat((float) dir.y);
        buf.writeFloat((float) dir.z);
        buf.writeFloat(scale);
        buf.writeFloat(extra);
        buf.writeInt(color);
        buf.writeInt(color2);
        buf.writeVarInt(duration);
        buf.writeVarInt(follow + 1);
        buf.writeVarInt(flags);
        buf.writeInt(seed);
    }

    public static VfxSpec read(FriendlyByteBuf buf) {
        ResourceLocation type = buf.readResourceLocation();
        Vec3 pos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 dir = new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
        return new VfxSpec(type, pos, dir, buf.readFloat(), buf.readFloat(), buf.readInt(), buf.readInt(),
                buf.readVarInt(), buf.readVarInt() - 1, buf.readVarInt(), buf.readInt());
    }
}
