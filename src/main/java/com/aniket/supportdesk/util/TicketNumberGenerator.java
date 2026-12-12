package com.aniket.supportdesk.util;

import com.aniket.supportdesk.repository.TicketRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class TicketNumberGenerator {

    private final TicketRepository ticketRepository;

    public TicketNumberGenerator(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    public String generateTicketNumber() {

        String year = String.valueOf(
                LocalDate.now().getYear()
        );

        long count = ticketRepository.count() + 1;

        return String.format(
                "TKT-%s-%05d",
                year,
                count
        );
    }
}