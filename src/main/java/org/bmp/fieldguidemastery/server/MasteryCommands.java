package org.bmp.fieldguidemastery.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.network.MasteryAction;
import java.util.UUID;

public final class MasteryCommands {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mastery")
            .then(Commands.literal("build").executes(c -> {
                BuildServer.action(c.getSource().getPlayerOrException(), new org.bmp.fieldguidemastery.network.BuildAction(org.bmp.fieldguidemastery.network.BuildAction.Action.OPEN, "", 0)); return 1;
            }))
            .then(Commands.literal("tricks").then(Commands.argument("challenge", StringArgumentType.word()).executes(c -> {
                try { TrickServer.open(c.getSource().getPlayerOrException(), UUID.fromString(StringArgumentType.getString(c,"challenge"))); }
                catch(IllegalArgumentException e) { c.getSource().sendFailure(Component.translatable("mastery.tricks.expired")); }
                return 1;
            })))
            .then(Commands.literal("coin").executes(c -> { CoinServer.open(c.getSource().getPlayerOrException()); return 1; }))
            .executes(c -> { MasteryServer.sync(c.getSource().getPlayerOrException(), c.getSource().getPlayerOrException(), true, ""); return 1; })
            .then(Commands.literal("research").then(Commands.argument("entry", ResourceLocationArgument.id())
                .executes(c -> { MasteryServer.begin(c.getSource().getPlayerOrException(),
                    ResourceLocationArgument.getId(c, "entry")); return 1; })))
            .then(Commands.literal("share").then(Commands.argument("entry", ResourceLocationArgument.id())
                .executes(c -> { MasteryServer.share(c.getSource().getPlayerOrException(),
                    ResourceLocationArgument.getId(c, "entry")); return 1; })))
            .then(Commands.literal("privacy").executes(c -> {
                MasteryServer.action(c.getSource().getPlayerOrException(), new MasteryAction(MasteryAction.Action.PRIVACY, "")); return 1;
            }))
            .then(Commands.literal("view").then(Commands.argument("owner", StringArgumentType.word())
                .then(Commands.argument("entry", ResourceLocationArgument.id()).executes(c -> {
                    try {
                        MasteryServer.view(c.getSource().getPlayerOrException(), UUID.fromString(StringArgumentType.getString(c, "owner")),
                            ResourceLocationArgument.getId(c, "entry"));
                    } catch (IllegalArgumentException e) { c.getSource().sendFailure(Component.translatable("mastery.private")); }
                    return 1;
                })))));
        dispatcher.register(Commands.literal("mastery").then(Commands.literal("compare")
            .then(Commands.argument("owner", StringArgumentType.word()).then(Commands.argument("entry", ResourceLocationArgument.id())
                .executes(c -> {
                    try {
                        MasteryServer.compare(c.getSource().getPlayerOrException(),
                                UUID.fromString(StringArgumentType.getString(c, "owner")), ResourceLocationArgument.getId(c, "entry"));
                    } catch (IllegalArgumentException e) { c.getSource().sendFailure(Component.translatable("mastery.private")); }
                    return 1;
                })))));
    }
    private MasteryCommands() {}
}
