package com.bgsoftware.wildstacker.listeners;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

@SuppressWarnings("unused")
public final class ServerTickListener implements Listener {

    private static final Queue<Runnable> TICK_END_TASKS = new ConcurrentLinkedQueue<>();

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onServerTickEnd(ServerTickEndEvent e) {
        Runnable task;
        while ((task = TICK_END_TASKS.poll()) != null) {
            try {
                task.run();
            } catch (Throwable error) {
                error.printStackTrace();
            }
        }
    }

    public static void addTickEndTask(Runnable code) {
        TICK_END_TASKS.add(code);
    }

}
