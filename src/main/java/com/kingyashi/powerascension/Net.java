package com.kingyashi.powerascension;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class Net {
    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("powerascension", path); }

    /** Join check. Bump the number whenever the protocol changes. */
    public record Hello() implements CustomPacketPayload {
        public static final Type<Hello> TYPE = new Type<>(id("hello_v2"));
        public static final StreamCodec<ByteBuf, Hello> CODEC = StreamCodec.unit(new Hello());
        public Type<Hello> type() { return TYPE; }
    }

    public record Cast(int slot) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(id("cast"));
        public static final StreamCodec<ByteBuf, Cast> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Cast::slot, Cast::new);
        public Type<Cast> type() { return TYPE; }
    }
}
