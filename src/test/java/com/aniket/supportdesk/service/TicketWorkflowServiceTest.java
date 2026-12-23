package com.aniket.supportdesk.service;

import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TicketWorkflowServiceTest {

    private final TicketWorkflowService workflow = new TicketWorkflowService();

    @Test
    void happyPathIsAllowed() {
        assertDoesNotThrow(() -> workflow.validate(TicketStatus.OPEN, TicketStatus.ASSIGNED));
        assertDoesNotThrow(() -> workflow.validate(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS));
        assertDoesNotThrow(() -> workflow.validate(TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED));
        assertDoesNotThrow(() -> workflow.validate(TicketStatus.RESOLVED, TicketStatus.CLOSED));
    }

    @Test
    void reopenPathIsAllowed() {
        assertDoesNotThrow(() -> workflow.validate(TicketStatus.RESOLVED, TicketStatus.REOPENED));
        assertDoesNotThrow(() -> workflow.validate(TicketStatus.REOPENED, TicketStatus.IN_PROGRESS));
    }

    @Test
    void arbitraryJumpsAreRejected() {
        assertThrows(InvalidTicketStateException.class,
                () -> workflow.validate(TicketStatus.OPEN, TicketStatus.RESOLVED));
        assertThrows(InvalidTicketStateException.class,
                () -> workflow.validate(TicketStatus.IN_PROGRESS, TicketStatus.CLOSED));
        assertThrows(InvalidTicketStateException.class,
                () -> workflow.validate(TicketStatus.REOPENED, TicketStatus.RESOLVED));
    }

    @Test
    void closedTicketsCannotMoveAnywhere() {
        for (TicketStatus target : TicketStatus.values()) {
            assertThrows(InvalidTicketStateException.class,
                    () -> workflow.validate(TicketStatus.CLOSED, target));
        }
    }

    @Test
    void sameStatusIsRejected() {
        assertThrows(InvalidTicketStateException.class,
                () -> workflow.validate(TicketStatus.OPEN, TicketStatus.OPEN));
    }

    @Test
    void assignedAndReopenedCannotBeSetManually() {
        assertThrows(InvalidTicketStateException.class,
                () -> workflow.validateManualChange(TicketStatus.OPEN, TicketStatus.ASSIGNED));
        assertThrows(InvalidTicketStateException.class,
                () -> workflow.validateManualChange(TicketStatus.RESOLVED, TicketStatus.REOPENED));
    }

    @Test
    void manualChangeAllowsNormalProgress() {
        assertDoesNotThrow(() -> workflow.validateManualChange(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS));
        assertDoesNotThrow(() -> workflow.validateManualChange(TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED));
        assertDoesNotThrow(() -> workflow.validateManualChange(TicketStatus.RESOLVED, TicketStatus.CLOSED));
    }

    @Test
    void nextManualStatusesListsOnlyHandSettableTargets() {
        assertEquals(List.of(TicketStatus.IN_PROGRESS), workflow.nextManualStatuses(TicketStatus.OPEN));
        assertEquals(List.of(TicketStatus.RESOLVED), workflow.nextManualStatuses(TicketStatus.IN_PROGRESS));
        assertEquals(List.of(TicketStatus.CLOSED), workflow.nextManualStatuses(TicketStatus.RESOLVED));
        assertTrue(workflow.nextManualStatuses(TicketStatus.CLOSED).isEmpty());
    }
}
