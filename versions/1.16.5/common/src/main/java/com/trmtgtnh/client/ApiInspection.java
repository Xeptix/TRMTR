package com.trmtgtnh.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;

import com.trmtgtnh.api.Inspection;
import com.trmtgtnh.api.Wear;
import com.trmtgtnh.apihost.AskedPosition;
import com.trmtgtnh.apihost.InspectionRecord;
import com.trmtgtnh.apiload.ApiHooks;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.erosion.ErosionState;
import com.trmtgtnh.network.TrmtNetwork;

/**
 * A client's half of trmtr-api's {@code Queries.inspect}: what this client knows of a position, and the
 * server's figures for the one position a mod last asked about.
 *
 * <p>
 * Before 1.1 "toward next", "recovers in" and "last step", and the reinforcement and ward of unworn ground, reached
 * only this mod's own tooltips, through {@link InspectionCache}, the crosshair's slot: a tooltip mod reading the API
 * on a client could not say them. They are asked for here the same way, through the same request and reply, into a
 * slot of the API's own ({@link AskedPosition}), so a mod asking about one block and the crosshair about another never
 * take each other's answers.
 *
 * <p>
 * The rest is the client's own and needs no answer: the path light, which this client holds for every loaded square
 * because it draws it ({@link ClientLightCache}); the record, as {@code wearAt} gives it; and whether a worn square is
 * drawn: a ghost stands there and the record this client holds for it shows. The painter puts a ghost wherever this
 * client draws wear and takes it back wherever it does not, under a block its settings hide wear beneath included.
 * Unlike the 1.7.10 edition's stand-ins, this edition's ghost carries no family or stage of its own, and its model
 * draws nothing worn without a record: so through the tick in which a record has left the cache and the ghost not
 * yet been taken back, the client keeps the record it left ("Keep the record"), the ghost is drawn from it, and
 * the square is answered as worn and drawn, cut to its family and stage as the 1.7.10 edition answers it (API.md,
 * "Inspecting a position").
 *
 * <p>
 * Client thread only.
 */
public final class ApiInspection {

    private static final AskedPosition ASKED = new AskedPosition();

    private ApiInspection() {}

    /** What this client knows of a position, asking the server for its figures when the slot says to. */
    public static Inspection inspect(ClientLevel world, int x, int y, int z) {
        if (ASKED.poll(x, y, z, world.getGameTime())) TrmtNetwork.requestInspection(x, y, z);
        Block block = world.getBlockState(new BlockPos(x, y, z))
            .getBlock();
        boolean ghost = com.trmtgtnh.block.ModBlocks.isGhost(block);
        short state = drawnState(x, y, z, ghost);
        Wear wear = ApiHooks.clientWearAt(world, x, y, z);
        return of(
            ASKED,
            x,
            y,
            z,
            state,
            ClientLightCache.get()
                .at(x, y, z),
            ghost,
            wear);
    }

    /**
     * The record a square is answered from: the one this client holds, or, where it holds none and a ghost still
     * stands, the one kept for the tick the ghost outlives it, cut to what the 1.7.10 edition's stand-in holds.
     */
    static short drawnState(int x, int y, int z, boolean ghost) {
        short state = ClientErosionCache.get()
            .stateAt(x, y, z);
        return state == ErosionState.NONE && ghost ? ClientErosionCache.get()
            .keptAnswer(x, y, z) : state;
    }

    /**
     * The answer, from the slot and what the client holds, apart from the world so a test can ask it. The
     * reinforcement of a drawn record is in its packed state, so it is told before the server answers; anything else
     * of the server's waits for its reply. Each feature switched off reads as none, as this mod's tooltips say nothing
     * of it. A square is drawn where a ghost stands and its record shows.
     *
     * @param glow the path light this client holds there: its level in the low four bits, its color in the next four
     */
    static Inspection of(AskedPosition asked, int x, int y, int z, short state, int glow, boolean ghost, Wear wear) {
        boolean told = asked.has(x, y, z);
        boolean drawn = ghost && state != ErosionState.NONE && ErosionState.layerOf(state) >= 0;
        int reinforce = told ? asked.reinforce() : state == ErosionState.NONE ? 0 : ErosionState.reinforceOf(state);
        boolean lit = TrmtConfig.lightEnabled;
        return new InspectionRecord(
            told,
            told ? InspectionRecord.towardNext(asked.wear(), asked.threshold()) : InspectionRecord.UNTOLD,
            told ? asked.recoverySeconds() : InspectionRecord.UNTOLD,
            told ? asked.untouchedSeconds() : InspectionRecord.UNTOLD,
            TrmtConfig.reinforceEnabled ? reinforce : 0,
            told && TrmtConfig.wardEnabled ? asked.ward() : 0,
            lit ? glow & 0xF : 0,
            lit ? (glow >> 4) & 0xF : 0,
            drawn,
            wear);
    }

    /** Takes the server's reply, when it is for the position held. */
    public static void accept(int x, int y, int z, float wear, float threshold, int untouchedSeconds,
        int recoverySeconds, int reinforce, int ward) {
        ASKED.accept(x, y, z, wear, threshold, untouchedSeconds, recoverySeconds, reinforce, ward);
    }

    /** Forgets the position on leaving a server, so no answer from one world is read in the next. */
    public static void clear() {
        ASKED.clear();
    }
}
