package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.game.TrickRun;
import java.util.UUID;

public record TrickAction(Action action, UUID screen, UUID target, String medal, TrickRun.Mode mode, int cosmetic, byte[] replay) implements CustomPacketPayload {
    public enum Action { OPEN, START, FINISH, INVITE, STYLE, CANCEL }
    public TrickAction {
        replay = replay.clone();
        if (replay.length > TrickRun.MAX_REPLAY) throw new IllegalArgumentException("Oversized replay");
    }
    public static final Type<TrickAction> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "trick_action"));
    public static final StreamCodec<FriendlyByteBuf, TrickAction> CODEC = StreamCodec.ofMember((p,b) -> {
        b.writeEnum(p.action()); b.writeUUID(p.screen()); b.writeUUID(p.target()); b.writeUtf(p.medal(),256);
        b.writeEnum(p.mode()); b.writeVarInt(p.cosmetic()); b.writeByteArray(p.replay());
    }, b -> new TrickAction(b.readEnum(Action.class),b.readUUID(),b.readUUID(),b.readUtf(256),
            b.readEnum(TrickRun.Mode.class),b.readVarInt(),b.readByteArray(TrickRun.MAX_REPLAY)));
    @Override public Type<TrickAction> type() { return TYPE; }
}
