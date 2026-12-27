package me.payfx;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PayFx implements ClientModInitializer {
    // Matches: "Steve paid you $1.5M" / "Steve paid you $ 1,500,000"
    private static final Pattern PAY = Pattern.compile(
            "^(\\.?\\w{2,17}) paid you \\$ ?([\\d,]+(?:\\.\\d+)?) ?([KMBT]?)\\.?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern AMOUNT = Pattern.compile("^\\$?([\\d,]+(?:\\.\\d+)?)([KMBT]?)$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.of("payfx", "overlay"), Animations::render);

        // Server messages only, so players typing "X paid you $1B" in chat can't fake it
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            String line = message.getString().replaceAll("\u00a7.", "").trim();
            Matcher m = PAY.matcher(line);
            if (m.matches()) Animations.queue(m.group(1), parse(m.group(2), m.group(3)));
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommandManager.literal("payfx")
                        .then(ClientCommandManager.literal("test")
                                .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> {
                                            Matcher m = AMOUNT.matcher(StringArgumentType.getString(ctx, "amount"));
                                            if (m.matches()) Animations.queue("TestGuy", parse(m.group(1), m.group(2)));
                                            else ctx.getSource().sendError(Text.literal("Try 5k, 1m, 2.5b"));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("skip").executes(ctx -> {
                            Animations.clear();
                            return 1;
                        }))));
    }

    static double parse(String number, String suffix) {
        double value = Double.parseDouble(number.replace(",", ""));
        return value * switch (suffix.toUpperCase(Locale.ROOT)) {
            case "K" -> 1e3;
            case "M" -> 1e6;
            case "B" -> 1e9;
            case "T" -> 1e12;
            default -> 1;
        };
    }
}
