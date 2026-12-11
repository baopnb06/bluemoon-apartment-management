package com.example.demo.service;

import com.example.demo.dto.Res05Dtos.ResidentStatisticsSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
public class AdminResidentStatisticsService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final JdbcTemplate jdbc;
    private final SystemResident systemResident;

    public AdminResidentStatisticsService(JdbcTemplate jdbc, SystemResident systemResident) {
        this.jdbc = jdbc;
        this.systemResident = systemResident;
    }

    @Transactional(readOnly = true)
    public ResidentStatisticsSummary getStatistics(LocalDate asOfDate, LocalDate fromDate, LocalDate toDate) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        LocalDate chốt = asOfDate == null ? today : asOfDate;
        LocalDate pFrom = fromDate == null ? chốt.withDayOfMonth(1) : fromDate;
        LocalDate pTo = toDate == null ? chốt : toDate;
        if (pTo.isBefore(pFrom)) {
            throw new ResponseStatusException(BAD_REQUEST, "Khoảng thời gian thống kê không hợp lệ.");
        }

        long totalApartments = count("SELECT COUNT(*) FROM apartments");
        long systemId = systemResident.idOrZero();
        long activeHouseholds = count(
                "SELECT COUNT(*) FROM households WHERE start_date <= ? AND (end_date IS NULL OR end_date > ?)",
                chốt, chốt);
        long distinctActiveResidents = count(
                """
                SELECT COUNT(DISTINCT m.resident_id)
                FROM memberships m
                JOIN households h ON h.id = m.household_id
                WHERE h.start_date <= ? AND (h.end_date IS NULL OR h.end_date > ?)
                  AND m.start_date <= ? AND (m.end_date IS NULL OR m.end_date > ?) AND m.resident_id <> ?
                """,
                chốt, chốt, chốt, chốt, systemId);
        long tempStay = count(
                """
                SELECT COUNT(DISTINCT m.resident_id)
                FROM residence_events e
                JOIN memberships m ON m.id = e.membership_id
                WHERE e.event_type = 'TEMPORARY_STAY'
                  AND e.effective_from <= ? AND (e.effective_to IS NULL OR e.effective_to > ?) AND m.resident_id <> ?
                """,
                chốt, chốt, systemId);
        long tempAbsence = count(
                """
                SELECT COUNT(DISTINCT m.resident_id)
                FROM residence_events e
                JOIN memberships m ON m.id = e.membership_id
                WHERE e.event_type = 'TEMPORARY_ABSENCE'
                  AND e.effective_from <= ? AND (e.effective_to IS NULL OR e.effective_to > ?) AND m.resident_id <> ?
                """,
                chốt, chốt, systemId);
        long eventsInPeriod = count(
                """
                SELECT COUNT(*) FROM residence_events e JOIN memberships m ON m.id = e.membership_id
                WHERE e.effective_from >= ? AND e.effective_from <= ? AND m.resident_id <> ?
                """, pFrom, pTo, systemId);

        return new ResidentStatisticsSummary(
                chốt, pFrom, pTo,
                totalApartments, activeHouseholds, distinctActiveResidents,
                tempStay, tempAbsence, eventsInPeriod
        );
    }

    private long count(String sql, Object... args) {
        Long val = jdbc.queryForObject(sql, Long.class, args);
        return val == null ? 0L : val;
    }
}
