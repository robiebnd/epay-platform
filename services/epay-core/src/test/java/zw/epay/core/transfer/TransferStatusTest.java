package zw.epay.core.transfer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static zw.epay.core.transfer.TransferStatus.*;

class TransferStatusTest {

    @Test
    void unknownCanOnlyBeResolvedBySucceededOrFailed() {
        assertTrue(UNKNOWN.canMoveTo(SUCCEEDED));
        assertTrue(UNKNOWN.canMoveTo(FAILED));
        assertFalse(UNKNOWN.canMoveTo(PROCESSING));
        assertFalse(UNKNOWN.canMoveTo(EXPIRED));
        assertFalse(UNKNOWN.canMoveTo(CANCELLED));
    }

    @Test
    void terminalStatesNeverMove() {
        for (TransferStatus terminal : new TransferStatus[]{SUCCEEDED, FAILED, EXPIRED, CANCELLED}) {
            assertTrue(terminal.isTerminal());
            for (TransferStatus next : TransferStatus.values()) {
                assertFalse(terminal.canMoveTo(next), terminal + " -> " + next);
            }
        }
    }

    @Test
    void processingCannotBeCancelledOnceSent() {
        assertFalse(PROCESSING.canMoveTo(CANCELLED));
        assertFalse(PROCESSING.canMoveTo(EXPIRED));
    }
}
