package com.trmtgtnh.client;

import net.minecraft.block.Block;
import net.minecraft.client.multiplayer.WorldClient;

import com.trmtgtnh.api.Inspection;
import com.trmtgtnh.api.Wear;
import com.trmtgtnh.apihost.AskedPosition;
import com.trmtgtnh.apihost.InspectionRecord;
import com.trmtgtnh.apiload.ApiHooks;
import com.trmtgtnh.block.GhostBlock;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.erosion.ErosionState;
import com.trmtgtnh.network.TrmtNetwork;

/**
 * A client's half of trmtr-api's {@code Queries.inspect} (1.1): what this client knows of a position, and the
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
 * drawn, which here is whether a ghost stands there: the painter puts one wherever this client draws wear and takes it
 * back wherever it does not, under a block its settings hide wear beneath included. Through the tick in which a
 * record has left the cache and the ghost not yet been taken back, the ghost is still drawn, and {@code wearAt}
 * answers it from the ghost itself.
 *
 * <p>
 * Client thread only.
 */
public final class ApiInspection {

    private static final AskedPosition ASKED = new AskedPosition();

    private ApiInspection() {}

    /** What this client knows of a position, asking the server for its figures when the slot says to. */
    public static Inspection inspect(WorldClient world, int x, int y, int z) {
        if (ASKED.poll(x, y, z, world.getTotalWorldTime())) TrmtNetwork.requestInspection(x, y, z);
        Block block = world.getBlock(x, y, z);
        short state = ClientErosionCache.get()
            .stateAt(x, y, z);
        Wear wear = ApiHooks.clientWearAt(world, x, y, z);
        return of(
            ASKED,
            x,
            y,
            z,
            state,
            ClientLightCache.get()
                .at(x, y, z),
            block instanceof GhostBlock,
            wear);
    }

    /**
     * The answer, from the slot and what the client holds, apart from the world so a test can ask it. The
     * reinforcement of a drawn record is in its packed state, so it is told before the server answers; anything else
     * of the server's waits for its reply. Each feature switched off reads as none, as this mod's tooltips say nothing
     * of it.
     *
     * @param glow the path light this client holds there: its level in the low four bits, its color in the next four
     */
    static Inspection of(AskedPosition asked, int x, int y, int z, short state, int glow, boolean ghost, Wear wear) {
        boolean told = asked.has(x, y, z);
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
            ghost,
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
