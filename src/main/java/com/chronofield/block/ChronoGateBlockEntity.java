package com.chronofield.block;

import com.chronofield.config.ChronoFieldConfig;
import com.chronofield.core.AnchorAccess;
import com.chronofield.core.GateMath;
import com.chronofield.core.GateRecording;
import com.chronofield.core.GateSettings;
import com.chronofield.feature.ChronoGates;
import com.chronofield.network.ModNetworking;
import com.chronofield.network.OpenGateScreenPayload;
import com.chronofield.registry.ModRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One gate of a track. The start gate keeps the settings and recordings; recordings never leave the server,
 * so this block entity sends no update tag.
 */
public class ChronoGateBlockEntity extends BlockEntity {
    private static final int VALIDATE_INTERVAL = 20;
    private static final int FINISH_SIGNAL_TICKS = 10;
    private static final double REDSTONE_START_RANGE = 8.0;
    /** How far from the gate a player's position is remembered: the longest step plus half the widest plane. */
    private static final double WATCH_RANGE = 17.0;

    @Nullable private UUID owner;
    @Nullable private BlockPos partner;
    private GateSettings settings = GateSettings.DEFAULT;
    @Nullable private GateRecording last;
    @Nullable private GateRecording best;
    private int signalTicks;
    private final Map<UUID, Vec3> previous = new HashMap<>();

    public ChronoGateBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.CHRONO_GATE_BE, pos, state);
    }

    public ChronoGateBlock.Role role() {
        return getBlockState().getValue(ChronoGateBlock.ROLE);
    }

    @Nullable
    public BlockPos partner() {
        return partner;
    }

    public GateSettings settings() {
        return settings;
    }

    @Nullable
    public GateRecording last() {
        return last;
    }

    @Nullable
    public GateRecording best() {
        return best;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    public int comparatorSignal() {
        return signalTicks > 0 ? 15 : 0;
    }

    /** The gate holding this track's settings: the start, if loaded. */
    public ChronoGateBlockEntity startGate() {
        return role() == ChronoGateBlock.Role.FINISH && partner != null && level.isLoaded(partner)
                && level.getBlockEntity(partner) instanceof ChronoGateBlockEntity start ? start : this;
    }

    public boolean mayConfigure(ServerPlayer player) {
        boolean allowed = player.level().mayInteract(player, worldPosition) && AnchorAccess.mayConfigure(
                owner, player.getUUID(), player.hasPermissions(2),
                ChronoFieldConfig.get().anchorOwnerOnly);
        if (!allowed) player.displayClientMessage(Component.translatable("message.chronofield.gate_locked"), true);
        return allowed;
    }

    /** Permission for both this gate and the one holding the settings. */
    public boolean mayConfigureTrack(ServerPlayer player) {
        if (role() == ChronoGateBlock.Role.FINISH && partner != null && !level.isLoaded(partner)) {
            player.displayClientMessage(Component.translatable("message.chronofield.gate_locked"), true);
            return false;
        }
        ChronoGateBlockEntity start = startGate();
        return mayConfigure(player) && (start == this || start.mayConfigure(player));
    }

    public void openScreenFor(ServerPlayer player) {
        if (!mayConfigureTrack(player)) return;
        ChronoGateBlockEntity start = startGate();
        ModNetworking.sendToPlayer(player, new OpenGateScreenPayload(worldPosition, start.settings,
                start.last == null ? 0 : start.last.duration(), start.best == null ? 0 : start.best.duration()));
    }

    /** New settings for the track; call on {@link #startGate()}. */
    public void apply(GateSettings next, boolean clearRecordings) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        GateSettings old = settings;
        settings = next;
        if (partner != null && level.isLoaded(partner) && level.getBlockEntity(partner) instanceof ChronoGateBlockEntity other) {
            other.settings = other.settings.withWidth(next.width());
            other.setChanged();
        }
        if (clearRecordings) {
            last = null;
            best = null;
        }
        if (!next.enabled()) {
            ChronoGates.dropTrack(serverLevel, worldPosition);
        } else if (clearRecordings) {
            ChronoGates.stopGhosts(serverLevel, worldPosition);
        } else if (next.replayOnRedstone() != old.replayOnRedstone() || next.repeat() != old.repeat()) {
            ChronoGates.stopReplay(serverLevel, worldPosition);
        }
        setChanged();
    }

    /** Makes {@code start} and {@code finish} one track, leaving whatever tracks they were in. */
    public static void pair(ChronoGateBlockEntity start, ChronoGateBlockEntity finish) {
        start.unpairBoth();
        finish.unpairBoth();
        start.join(finish.worldPosition, ChronoGateBlock.Role.START);
        finish.settings = finish.settings.withWidth(start.settings.width());
        finish.join(start.worldPosition, ChronoGateBlock.Role.FINISH);
    }

    private void join(BlockPos other, ChronoGateBlock.Role role) {
        partner = other.immutable();
        level.setBlock(worldPosition, getBlockState().setValue(ChronoGateBlock.ROLE, role), Block.UPDATE_CLIENTS);
        setChanged();
    }

    private void unpairBoth() {
        ChronoGateBlockEntity other = linked();
        unpair();
        if (other != null) other.unpair();
    }

    /** The partner gate, if it is loaded and still points back here. */
    @Nullable
    private ChronoGateBlockEntity linked() {
        return partner != null && level.isLoaded(partner)
                && level.getBlockEntity(partner) instanceof ChronoGateBlockEntity other
                && worldPosition.equals(other.partner) && other.role() != role() ? other : null;
    }

    private void dropRuns() {
        if (!(level instanceof ServerLevel serverLevel) || partner == null) return;
        boolean finish = role() == ChronoGateBlock.Role.FINISH;
        // A finish left behind in an unloaded chunk must not stop the track its old start has since formed
        if (finish && level.isLoaded(partner) && level.getBlockEntity(partner) instanceof ChronoGateBlockEntity start
                && !worldPosition.equals(start.partner)) return;
        ChronoGates.dropTrack(serverLevel, finish ? partner : worldPosition);
    }

    private void unpair() {
        if (partner == null) return;
        dropRuns();
        partner = null;
        last = null;
        best = null;
        previous.clear();
        level.setBlock(worldPosition, getBlockState().setValue(ChronoGateBlock.ROLE, ChronoGateBlock.Role.UNPAIRED),
                Block.UPDATE_CLIENTS);
        setChanged();
    }

    public void onRemoved() {
        dropRuns();
        ChronoGateBlockEntity other = linked();
        if (other != null) other.unpair();
    }

    public void onPulse(ServerLevel serverLevel) {
        if (partner == null) return;
        if (role() == ChronoGateBlock.Role.FINISH && !serverLevel.isLoaded(partner)) return;
        ChronoGateBlockEntity start = startGate();
        if (start.role() != ChronoGateBlock.Role.START || !start.settings.enabled()) return;
        if (start == this && settings.recordOnRedstone()) {
            ServerPlayer nearest = null;
            double range = REDSTONE_START_RANGE * REDSTONE_START_RANGE;
            Vec3 center = Vec3.atCenterOf(worldPosition);
            for (ServerPlayer player : serverLevel.players()) {
                double distance = player.position().distanceToSqr(center);
                if (distance <= range && ChronoGates.isEligible(player)) {
                    range = distance;
                    nearest = player;
                }
            }
            if (nearest != null) ChronoGates.startRun(serverLevel, this, nearest);
        } else if (start.settings.replayOnRedstone()) {
            ChronoGates.toggleReplay(serverLevel, start);
        }
    }

    /** Called on the finish gate when a runner goes through. */
    public void showFinishSignal() {
        signalTicks = FINISH_SIGNAL_TICKS;
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    /** Stores a finished run; call on the start gate. */
    public void store(GateRecording run) {
        last = run;
        if (best == null || run.duration() < best.duration()) best = run;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChronoGateBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (be.signalTicks > 0 && --be.signalTicks == 0) level.updateNeighbourForOutputSignal(pos, state.getBlock());
        if (be.partner == null) return;
        if ((level.getGameTime() + pos.asLong()) % VALIDATE_INTERVAL == 0 && level.isLoaded(be.partner)
                && be.linked() == null) {
            be.unpair();
            return;
        }
        boolean watching = switch (be.role()) {
            case START -> be.settings.enabled() && !be.settings.recordOnRedstone();
            case FINISH -> ChronoGates.hasRuns(serverLevel, be.partner);
            case UNPAIRED -> false;
        };
        if (watching) {
            be.watch(serverLevel, pos, state);
        } else if (!be.previous.isEmpty()) {
            be.previous.clear();
        }
    }

    /** Tests every nearby player's step since the last tick against the trigger plane. */
    private void watch(ServerLevel level, BlockPos pos, BlockState state) {
        if (!previous.isEmpty()) {
            var playerList = level.getServer().getPlayerList();
            previous.keySet().removeIf(id -> {
                ServerPlayer player = playerList.getPlayer(id);
                return player == null || player.level() != level || !isWatched(player);
            });
        }
        boolean alongX = state.getValue(ChronoGateBlock.FACING).getAxis() == Direction.Axis.X;
        for (ServerPlayer player : level.players()) {
            if (!isWatched(player)) continue;
            Vec3 to = player.position();
            Vec3 from = previous.put(player.getUUID(), to);
            if (from != null && GateMath.crosses(from, to, pos, alongX, settings.width())) {
                ChronoGates.passed(level, this, player);
            }
        }
    }

    private boolean isWatched(ServerPlayer player) {
        return Math.abs(player.getX() - worldPosition.getX() - 0.5) <= WATCH_RANGE
                && Math.abs(player.getZ() - worldPosition.getZ() - 0.5) <= WATCH_RANGE
                && Math.abs(player.getY() - worldPosition.getY()) <= WATCH_RANGE
                && ChronoGates.isEligible(player);
    }

    /** A copy made with Ctrl + pick block takes the settings, not the track: recordings are too heavy for items. */
    @Override
    public void removeComponentsFromTag(CompoundTag output) {
        output.remove("Partner");
        output.remove("Last");
        output.remove("Best");
    }

    @Override
    protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
        super.saveAdditional(output, registries);
        if (owner != null) output.putString("Owner", owner.toString());
        if (partner != null) output.putLong("Partner", partner.asLong());
        output.putBoolean("Enabled", settings.enabled());
        output.putBoolean("RecordOnRedstone", settings.recordOnRedstone());
        output.putBoolean("ReplayOnRedstone", settings.replayOnRedstone());
        output.putBoolean("Repeat", settings.repeat());
        output.putBoolean("Race", settings.race());
        output.putInt("Width", settings.width());
        if (last != null) output.putByteArray("Last", last.encode());
        if (best != null) output.putByteArray("Best", best.encode());
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        try {
            String stored = input.getString("Owner");
            owner = stored.isEmpty() ? null : UUID.fromString(stored);
        } catch (IllegalArgumentException e) {
            owner = null;
        }
        partner = input.contains("Partner") ? BlockPos.of(input.getLong("Partner")) : null;
        GateSettings d = GateSettings.DEFAULT;
        settings = new GateSettings(
                input.contains("Enabled") ? input.getBoolean("Enabled") : d.enabled(),
                input.contains("RecordOnRedstone") ? input.getBoolean("RecordOnRedstone") : d.recordOnRedstone(),
                input.contains("ReplayOnRedstone") ? input.getBoolean("ReplayOnRedstone") : d.replayOnRedstone(),
                input.contains("Repeat") ? input.getBoolean("Repeat") : d.repeat(),
                input.contains("Race") ? input.getBoolean("Race") : d.race(),
                input.contains("Width") ? input.getInt("Width") : d.width());
        last = load(input, "Last");
        best = load(input, "Best");
    }

    @Nullable
    private static GateRecording load(CompoundTag input, String key) {
        if (!input.contains(key)) return null;
        byte[] bytes = input.getByteArray(key);
        return bytes.length == 0 ? null : GateRecording.decode(bytes);
    }
}
