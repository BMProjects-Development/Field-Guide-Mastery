package org.bmp.fieldguidemastery.server;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;

public final class MasteryCommands {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mastery")
                .executes(c -> { var p = c.getSource().getPlayerOrException(); MasteryServer.sync(p, p, true, ""); return 1; })
                .then(Commands.literal("share").then(Commands.argument("entry", ResourceLocationArgument.id())
                        .executes(c -> { MasteryServer.share(c.getSource().getPlayerOrException(), ResourceLocationArgument.getId(c, "entry")); return 1; }))));
    }
    private MasteryCommands() {}
}
