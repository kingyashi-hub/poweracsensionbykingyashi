package com.kingyashi.powerascension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class Progress {
    /** done = levels completed (0-60). task = "kill:zombie" or "mine:stone". */
    public record Data(int done, String task, int count) {
        static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("done").forGetter(Data::done),
                Codec.STRING.fieldOf("task").forGetter(Data::task),
                Codec.INT.fieldOf("count").forGetter(Data::count)).apply(i, Data::new));
        int stage() { return Math.min(done / 20, 2); }
        int level() { return done >= 60 ? 20 : done % 20 + 1; }
    }

    record Task(String key, int base, double step) {}

    private static final Task[][] POOL = {
        { new Task("kill:zombie", 10, 2), new Task("kill:skeleton", 10, 2), new Task("kill:spider", 10, 2),
          new Task("kill:creeper", 10, 2), new Task("mine:stone", 32, 8), new Task("mine:coal_ore", 16, 4),
          new Task("mine:iron_ore", 12, 3), new Task("mine:oak_log", 16, 4) },
        { new Task("kill:blaze", 15, 2), new Task("kill:wither_skeleton", 15, 2), new Task("kill:witch", 15, 2),
          new Task("mine:diamond_ore", 10, 1), new Task("mine:gold_ore", 16, 2), new Task("mine:obsidian", 10, 1) },
        { new Task("kill:enderman", 20, 2), new Task("kill:blaze", 20, 2), new Task("kill:wither_skeleton", 20, 2),
          new Task("mine:ancient_debris", 4, 0.5), new Task("mine:emerald_ore", 8, 1), new Task("mine:diamond_ore", 20, 2) }
    };

    static AttachmentType<Data> TYPE;

    /** World-wide owner list, so a power stays taken while its owner is offline. */
    static AttachmentType<Map<String, Integer>> OWNERS;

    private static Map<String, Integer> owners(ServerPlayer p) {
        return new HashMap<>(p.level().getServer().overworld().getAttachedOrElse(OWNERS, Map.of()));
    }

    private static void save(ServerPlayer p, Map<String, Integer> map) {
        p.level().getServer().overworld().setAttached(OWNERS, map);
    }

    static int power(ServerPlayer p) {
        return owners(p).getOrDefault(p.getStringUUID(), -1);
    }

    /** Gives a random free power. Nothing happens once all 20 are taken. */
    static void claim(ServerPlayer p) {
        Map<String, Integer> map = owners(p);
        if (map.containsKey(p.getStringUUID())) return;
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < Powers.ALL.length; i++) if (!map.containsValue(i)) free.add(i);
        if (free.isEmpty()) {
            p.sendSystemMessage(Component.literal("§7All 20 powers are already taken."));
            return;
        }
        int id = free.get(p.getRandom().nextInt(free.size()));
        map.put(p.getStringUUID(), id);
        save(p, map);
        p.sendSystemMessage(Component.literal("§6You received the power: §l" + Powers.ALL[id].name()));
    }

    static boolean setPower(ServerPlayer p, int id) {
        Map<String, Integer> map = owners(p);
        if (id >= 0 && map.containsValue(id)) return false;
        if (id < 0) map.remove(p.getStringUUID()); else map.put(p.getStringUUID(), id);
        save(p, map);
        return true;
    }

    static void register() {
        OWNERS = AttachmentRegistry.create(Net.id("owners"), b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)));
        TYPE = AttachmentRegistry.create(Net.id("progress"), b -> b.persistent(Data.CODEC).copyOnDeath());
    }

    static Data get(ServerPlayer p) {
        Data d = p.getAttached(TYPE);
        if (d == null || (d.done() < 60 && find(d) == null)) d = assign(p, d == null ? 0 : d.done(), "");
        return d;
    }

    private static Task find(Data d) {
        for (Task t : POOL[d.stage()]) if (t.key().equals(d.task())) return t;
        return null;
    }

    static int goal(Data d) {
        Task t = find(d);
        return t == null ? 0 : t.base() + (int) (t.step() * (d.level() - 1));
    }

    /** Picks a new personal task: other kind than last time, and not one another player holds. */
    static Data assign(ServerPlayer p, int done, String last) {
        Data d = new Data(done, "", 0);
        if (done < 60) {
            Set<String> taken = new HashSet<>();
            for (ServerPlayer o : p.level().getServer().getPlayerList().getPlayers()) {
                Data od = o == p ? null : o.getAttached(TYPE);
                if (od != null && od.stage() == d.stage()) taken.add(od.task());
            }
            List<Task> options = new ArrayList<>(List.of(POOL[d.stage()]));
            if (!last.isEmpty()) options.removeIf(t -> t.key().startsWith(last.substring(0, 5)));
            List<Task> free = options.stream().filter(t -> !taken.contains(t.key())).toList();
            if (!free.isEmpty()) options = free;
            d = new Data(done, options.get(p.getRandom().nextInt(options.size())).key(), 0);
        }
        p.setAttached(TYPE, d);
        return d;
    }

    static void advance(ServerPlayer p, String key) {
        if (power(p) < 0) return;
        Data d = get(p);
        if (d.done() >= 60 || !d.task().equals(key)) return;
        if (d.count() + 1 < goal(d)) {
            p.setAttached(TYPE, new Data(d.done(), d.task(), d.count() + 1));
        } else {
            Data next = assign(p, d.done() + 1, d.task());
            p.sendSystemMessage(Component.literal("§6§lLEVEL UP! §r" + describe(power(p), next)));
        }
    }

    static String describe(int id, Data d) {
        String name = "§c" + Powers.ALL[id].name();
        if (d.done() >= 60) return name + " §f| Stage 3 | MAX";
        String[] task = d.task().split(":");
        return name + " §f| Stage " + (d.stage() + 1) + " | Lv " + d.level() + " | "
                + (task[0].equals("kill") ? "Kill " : "Mine ") + task[1].replace('_', ' ')
                + " " + d.count() + "/" + goal(d);
    }
}
