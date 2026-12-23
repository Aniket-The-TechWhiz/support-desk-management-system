package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.TicketSearchCriteria;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TicketSearchCriteriaTest {

    @Test
    void emptyCriteriaProducesEmptyQueryString() {
        assertEquals("", new TicketSearchCriteria().queryString());
    }

    @Test
    void filtersAreIncludedAndEncoded() {
        TicketSearchCriteria c = new TicketSearchCriteria();
        c.setStatus(TicketStatus.OPEN);
        c.setPriority(TicketPriority.HIGH);
        c.setQ("wi fi");
        c.setOverdue(true);
        assertEquals("&status=OPEN&priority=HIGH&q=wi%20fi&overdue=true", c.queryString());
    }
}
