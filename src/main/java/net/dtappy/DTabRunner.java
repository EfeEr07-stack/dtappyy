package net.dtappy;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Ablauf: Obsidian setzen -> Crystal setzen -> Crystal schlagen -> Crystal setzen -> Crystal schlagen.
 * Schaust du auf einen Obsidian/Bedrock-Block, wird das Obsidian-Setzen uebersprungen.
 */
public class DTabRunner {
    private enum State { IDLE, OBSIDIAN, CRYSTAL1, HIT1, CRYSTAL2, HIT2 }

    private static State state = State.IDLE;
    private static int wait, timeout, prevSlot, firstCrystalId = -1;
    private static BlockPos obsPos;
    private static BlockHitResult targetHit;

    public static boolean running() { return state != State.IDLE; }

    // ---------- Slot-Erkennung ----------

    /** Gibt 0-8 (Hotbar), 9-35 (Inventar) oder -1 zurueck. */
    public static int findSlot(MinecraftClient mc, Item item) {
        if (mc.player == null) return -1;
        PlayerInventory inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) if (inv.getStack(i).isOf(item)) return i;
        if (DTabConfig.I.useInventory)
            for (int i = 9; i < 36; i++) if (inv.getStack(i).isOf(item)) return i;
        return -1;
    }

    public static String describe(MinecraftClient mc, Item item) {
        int s = findSlot(mc, item);
        if (s < 0) return "nicht gefunden";
        return s < 9 ? "Hotbar Slot " + (s + 1) : "Inventar (wird getauscht)";
    }

    private static boolean select(MinecraftClient mc, Item item) {
        int s = findSlot(mc, item);
        if (s < 0) return false;
        PlayerInventory inv = mc.player.getInventory();
        if (s < 9) {
            setSlot(mc, s);
        } else {
            // Item aus dem Inventar in den aktuell gewaehlten Hotbar-Slot tauschen
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, s,
                    inv.getSelectedSlot(), SlotActionType.SWAP, mc.player);
        }
        return true;
    }

    private static void setSlot(MinecraftClient mc, int slot) {
        PlayerInventory inv = mc.player.getInventory();
        if (inv.getSelectedSlot() != slot) {
            inv.setSelectedSlot(slot);
            mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        }
    }

    // ---------- Start / Tick ----------

    public static void start(MinecraftClient mc) {
        if (state != State.IDLE || mc.player == null || mc.world == null || mc.currentScreen != null) return;

        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            msg(mc, "Schau auf einen Block!");
            return;
        }
        Block block = mc.world.getBlockState(hit.getBlockPos()).getBlock();
        boolean base = block == Blocks.OBSIDIAN || block == Blocks.BEDROCK;

        if (findSlot(mc, Items.END_CRYSTAL) < 0) { msg(mc, "Keine End Crystals gefunden!"); return; }

        if (base) {
            obsPos = hit.getBlockPos();
        } else {
            if (findSlot(mc, Items.OBSIDIAN) < 0) { msg(mc, "Kein Obsidian gefunden!"); return; }
            obsPos = hit.getBlockPos().offset(hit.getSide());
            if (!mc.world.getBlockState(obsPos).isReplaceable()) { msg(mc, "Hier ist kein Platz!"); return; }
        }

        targetHit = hit;
        prevSlot = mc.player.getInventory().getSelectedSlot();
        firstCrystalId = -1;
        wait = 0;
        timeout = 0;
        state = base ? State.CRYSTAL1 : State.OBSIDIAN;
        tick(mc); // sofort loslegen, kein Tick verschenken
    }

    public static void tick(MinecraftClient mc) {
        if (state == State.IDLE) return;
        if (mc.player == null || mc.world == null) { state = State.IDLE; return; }
        int guard = 0;
        while (state != State.IDLE && guard++ < 8) {
            if (wait > 0) { wait--; return; }
            if (!step(mc)) return;
            wait = DTabConfig.I.delayTicks;
        }
    }

    private static boolean step(MinecraftClient mc) {
        switch (state) {
            case OBSIDIAN -> {
                if (!select(mc, Items.OBSIDIAN)) return abort(mc, "Kein Obsidian!");
                place(mc, targetHit);
                state = State.CRYSTAL1;
                return true;
            }
            case CRYSTAL1, CRYSTAL2 -> {
                if (!select(mc, Items.END_CRYSTAL)) return abort(mc, "Keine Crystals!");
                place(mc, new BlockHitResult(
                        new Vec3d(obsPos.getX() + 0.5, obsPos.getY() + 1, obsPos.getZ() + 0.5),
                        Direction.UP, obsPos, false));
                state = (state == State.CRYSTAL1) ? State.HIT1 : State.HIT2;
                timeout = 0;
                return true;
            }
            case HIT1, HIT2 -> {
                EndCrystalEntity c = findCrystal(mc);
                if (c == null) {
                    if (++timeout > 30) return abort(mc, "Crystal ist nicht erschienen.");
                    return false; // naechsten Tick nochmal versuchen (Server-Antwort abwarten)
                }
                mc.interactionManager.attackEntity(mc.player, c);
                mc.player.swingHand(Hand.MAIN_HAND);
                if (state == State.HIT1) {
                    firstCrystalId = c.getId();
                    state = State.CRYSTAL2;
                } else {
                    finish(mc);
                }
                return true;
            }
            default -> { return false; }
        }
    }

    private static EndCrystalEntity findCrystal(MinecraftClient mc) {
        Box box = new Box(obsPos.up());
        var list = mc.world.getEntitiesByClass(EndCrystalEntity.class, box,
                e -> e.isAlive() && e.getId() != firstCrystalId);
        return list.isEmpty() ? null : list.get(0);
    }

    private static void place(MinecraftClient mc, BlockHitResult hit) {
        ActionResult r = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        if (r.isAccepted()) mc.player.swingHand(Hand.MAIN_HAND);
    }

    private static void finish(MinecraftClient mc) {
        if (DTabConfig.I.switchBack) setSlot(mc, prevSlot);
        state = State.IDLE;
    }

    private static boolean abort(MinecraftClient mc, String m) {
        msg(mc, m);
        if (mc.player != null && DTabConfig.I.switchBack) setSlot(mc, prevSlot);
        state = State.IDLE;
        return false;
    }

    private static void msg(MinecraftClient mc, String s) {
        if (mc.player != null) mc.player.sendMessage(Text.literal("\u00a7d[Dtappy] \u00a7f" + s), true);
    }
}
