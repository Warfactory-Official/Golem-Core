package dev.golem.core.harness.mixin;

import dev.golem.core.harness.HarnessCommandResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if >=1.21 {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?} else {
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}
//? if >=26.4 {
/*import net.minecraft.commands.ParseBox;
*///?} else {
import com.mojang.brigadier.ParseResults;
//?}

/**
 * Harness: marks when the server starts and ends a command, so its errors can be told to the scenario that sent it. The
 * loaders' command events fire before the command runs and never learn how it went.
 */
@Mixin(Commands.class)
public class MixinHarnessCommands {

    //? if >=26.4 {
    /*@Inject(method = "performCommand", at = @At("HEAD"))
    private static void golem$harnessBegin(CommandSourceStack source, ParseBox.Result parsed, String text, CallbackInfo callback) {
        HarnessCommandResults.begin(text);
    }

    @Inject(method = "performCommand", at = @At("RETURN"))
    private static void golem$harnessEnd(CommandSourceStack source, ParseBox.Result parsed, String text, CallbackInfo callback) {
        HarnessCommandResults.end();
    }
    *///?} elif >=1.21 {
    @Inject(method = "performCommand", at = @At("HEAD"))
    private void golem$harnessBegin(ParseResults<CommandSourceStack> parsed, String text, CallbackInfo callback) {
        HarnessCommandResults.begin(text);
    }

    @Inject(method = "performCommand", at = @At("RETURN"))
    private void golem$harnessEnd(ParseResults<CommandSourceStack> parsed, String text, CallbackInfo callback) {
        HarnessCommandResults.end();
    }
    //?} else {
    /*@Inject(method = "performCommand", at = @At("HEAD"))
    private void golem$harnessBegin(ParseResults<CommandSourceStack> parsed, String text, CallbackInfoReturnable<Integer> callback) {
        HarnessCommandResults.begin(text);
    }

    @Inject(method = "performCommand", at = @At("RETURN"))
    private void golem$harnessEnd(ParseResults<CommandSourceStack> parsed, String text, CallbackInfoReturnable<Integer> callback) {
        HarnessCommandResults.end();
    }
    *///?}
}
