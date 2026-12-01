package dev.golem.core.client;

import net.minecraft.client.Minecraft;

/** Client-only. Krypton Hybrid loads block entity data on the network thread, where Sodium refuses chunk rebuilds. */
public final class ClientThread {

    private ClientThread() {}

    /** Runs {@code task} now when on the main thread, else on the main thread's next pass. */
    public static void run(Runnable task) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isSameThread()) task.run();
        else minecraft.execute(task);
    }
}
