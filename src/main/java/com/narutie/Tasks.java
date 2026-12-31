package com.narutie;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Длящиеся эффекты скиллов: выполняются каждый серверный тик. */
public final class Tasks {
    private Tasks() {}

    public interface Task {
        /** @return false, когда эффект закончился */
        boolean tick(int age);
    }

    private static final class Running {
        final Task task;
        int age;
        Running(Task task) { this.task = task; }
    }

    private static final List<Running> ACTIVE = new ArrayList<>();
    private static final List<Running> ADDED = new ArrayList<>();

    public static void add(Task task) {
        ADDED.add(new Running(task));
    }

    /** Эффект, который прерывается, если хозяин умер, вышел или сменил измерение. */
    public static void add(ServerPlayer owner, int duration, Task task) {
        ServerLevel level = owner.serverLevel();
        add(age -> age < duration && owner.isAlive() && !owner.hasDisconnected()
                && owner.serverLevel() == level && task.tick(age));
    }

    public static void tick() {
        ACTIVE.addAll(ADDED);
        ADDED.clear();
        ACTIVE.removeIf(r -> !r.task.tick(r.age++));
    }

    public static void clearAll() {
        ACTIVE.clear();
        ADDED.clear();
    }
}
