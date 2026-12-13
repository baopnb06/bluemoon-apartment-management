package com.example.demo.service;

import com.example.demo.entity.Resident;
import com.example.demo.enums.ResidentStatus;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.security.AccountPrincipal;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ResidentAccountAccess {
    private final MembershipRepository memberships;
    private final ResidentRepository residents;

    public ResidentAccountAccess(MembershipRepository memberships, ResidentRepository residents) {
        this.memberships = memberships;
        this.residents = residents;
    }

    public Residence scope(AccountPrincipal account) {
        Resident resident = account.residentId() == null ? null
                : residents.findById(account.residentId()).orElse(null);
        if (resident == null) {
            return new Residence(null, Set.of(), List.of(), false);
        }
        Set<String> legacyApartments = resident.getApartmentNumbers() == null ? Set.of() : resident.getApartmentNumbers();
        boolean hasMemberships = memberships.existsByResidentId(resident.getId());
        var current = hasMemberships
                ? memberships.findCurrentAccess(resident.getId(), LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")))
                : List.<MembershipRepository.ResidenceAccess>of();
        Set<String> apartmentNumbers = hasMemberships
                ? current.stream().map(MembershipRepository.ResidenceAccess::getApartmentNumber).collect(Collectors.toSet())
                : legacyApartments;
        var profile = new Profile(resident.getId(), resident.getFullName(), resident.getEmail(), resident.getPhone(),
                age(resident), resident.getStatus(), apartmentNumbers);
        return new Residence(profile, apartmentNumbers, current, hasMemberships);
    }

    static Long age(Resident resident) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (resident.getBirthDate() != null) return (long) Period.between(resident.getBirthDate(), today).getYears();
        if (resident.getBirthYear() != null) return (long) today.getYear() - resident.getBirthYear();
        return null;
    }

    public record Profile(Long id, String fullName, String email, String phone, Long age,
                          ResidentStatus status, Set<String> apartmentNumbers) {}

    public record Residence(Profile profile, Set<String> apartmentNumbers,
                            List<MembershipRepository.ResidenceAccess> current, boolean hasMemberships) {
        public boolean canSeeBill(String apartmentNumber, Long householdId) {
            if (!hasMemberships) {
                return householdId == null && apartmentNumbers.contains(apartmentNumber);
            }
            return current.stream().anyMatch(scope -> scope.getApartmentNumber().equals(apartmentNumber)
                    && scope.getHouseholdId().equals(householdId));
        }
    }
}
