package com.example.demo.service;

import com.example.demo.dto.ResidentDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Resident;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.HouseholdRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class ApartmentService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired
    private ApartmentRepository apartmentRepository;
    @Autowired
    private HouseholdRepository households;

    public Apartment findById(Long id) {
        Optional<Apartment> apartment = apartmentRepository.findById(id);
        return apartment.orElseThrow(() -> new RuntimeException("Căn hộ không tồn tại"));
    }
    public List<Apartment> findAllById(List<Long> id) {
        return apartmentRepository.findAllById(id);
    }
    public Apartment save(Apartment apartment) {
        return apartmentRepository.save(apartment);
    }
    public List<Apartment> save(List<Apartment> apartment) {
        return apartmentRepository.saveAll(apartment);
    }
    
    public List<String> getApartmentNumbers() {
        List<Apartment> apartments = apartmentRepository.findAll();
        List<String> apartmentNumbers = new ArrayList<>();
        for (Apartment apartment : apartments) {
            apartmentNumbers.add(apartment.getApartmentNumber());
        }
        return apartmentNumbers;
    }

    public Apartment getApartmentByNumber(String apartmentNumber) {
        return apartmentRepository.findByApartmentNumber(apartmentNumber);
    }

    @Transactional
    public void deleteResident(Set<String> apartmentNumbers, Resident resident) {
        resident.getApartmentNumbers().removeAll(apartmentNumbers);
        for (String apartmentNumber : apartmentNumbers.stream().sorted().toList()) {
            Apartment apartment = apartmentRepository.findLockedByNumber(apartmentNumber).orElse(null);
            if (apartment == null) continue;

            Set<Long> residentIds = apartment.getResidentIds();
            if (residentIds != null) {
                residentIds.remove(resident.getId());
                apartment.setResidentIds(residentIds);

                if (residentIds.isEmpty() && apartment.getStatus() == ApartmentStatus.RENT
                        && !households.hasEffectiveHousehold(apartment.getId(), LocalDate.now(BUSINESS_ZONE))) {
                    apartment.setStatus(ApartmentStatus.VACANT);
                }

                apartmentRepository.save(apartment);
            }
        }
    }
    
    public void updateResident(Set<String> apartmentNumbers, Resident resident) {
        resident.getApartmentNumbers().addAll(apartmentNumbers);
        for (String apartmentNumber : apartmentNumbers) {
            Apartment apartment = getApartmentByNumber(apartmentNumber);

            Set<Long> residentIds = apartment.getResidentIds();
            if (residentIds == null) {
                residentIds = new HashSet<>();
            }
            boolean isFirstResident = residentIds.isEmpty();

            residentIds.add(resident.getId());
            apartment.setResidentIds(residentIds);

            if (isFirstResident && apartment.getStatus() == ApartmentStatus.VACANT) {
                apartment.setStatus(ApartmentStatus.RENT);
            }

            apartmentRepository.save(apartment);

            // Fees are issued per billing campaign, never as ad hoc apartment bills.
        }
    }
    
    @Transactional
    public void updateResident(Resident resident, ResidentDTO userDTO) {
        Set<String> A = resident.getApartmentNumbers();
        Set<String> B = userDTO.getApartmentNumbers();
        if (A == null) {
            A = new HashSet<>();
        }
        if (B == null) {
            B = new HashSet<>();
        }
        Set<String> deletedApartments = new HashSet<>(A);
        deletedApartments.removeAll(B);
        Set<String> addedApartments = new HashSet<>(B);
        addedApartments.removeAll(A);

        if (deletedApartments != null && !deletedApartments.isEmpty()) {
            deleteResident(deletedApartments, resident);
        }
        if (addedApartments != null && !addedApartments.isEmpty()) {
            updateResident(addedApartments, resident);
        }
//        residentRepository.save(resident);
    }

    public void deleteResident(Resident resident) {
        Set<String> apartmentNumbers = resident.getApartmentNumbers();
        deleteResident(apartmentNumbers, resident);
    }

    public void updateResident(Resident resident) {
        Set<String> apartmentNumbers = resident.getApartmentNumbers();
        updateResident(apartmentNumbers, resident);
    }

    public Apartment findByApartmentNumber(String apartmentNumber) {
        return apartmentRepository.findByApartmentNumber(apartmentNumber);
    }
}
