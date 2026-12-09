package com.example.demo.dto;

import java.time.LocalDate;

public final class Res05Dtos {
    private Res05Dtos() {}

    public record ResidentStatisticsSummary(
            LocalDate asOfDate,
            LocalDate periodFrom,
            LocalDate periodTo,
            long totalApartments,
            long activeHouseholds,
            long distinctActiveResidents,
            long temporaryStayCount,
            long temporaryAbsenceCount,
            long eventsInPeriod
    ) {}
}
