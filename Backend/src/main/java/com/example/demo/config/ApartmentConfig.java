package com.example.demo.config;

import com.example.demo.entity.Apartment;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.repository.ApartmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;

@Component
@ConditionalOnProperty(name = "app.demo.seed-apartments", havingValue = "true")
public class ApartmentConfig implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(ApartmentConfig.class);

    private final ApartmentRepository apartmentRepository;

    public ApartmentConfig(ApartmentRepository apartmentRepository) {
        this.apartmentRepository = apartmentRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (apartmentRepository.count() > 0) {
            log.info("Demo apartment seed skipped: apartment table is populated.");
            return;
        }

        // Use the same sample data whenever an empty demo database is initialized.
        Random random = new Random(1L);
        List<Apartment> apartments = new ArrayList<>();
        int apartmentCounter = 1;

        for (int floor = 1; floor <= 10; floor++) {
            for (int unit = 1; unit <= 5; unit++) {
                Apartment apartment = new Apartment();
                apartment.setApartmentNumber(String.format(Locale.ROOT, "A%04d", apartmentCounter++));
                apartment.setFloor(floor);
                apartment.setStatus(ApartmentStatus.VACANT);
                apartment.setBillIds(new HashSet<>());
                apartment.setResidentIds(new HashSet<>());

                if (floor == 1) {
                    apartment.setType(ApartmentType.KIOT);
                    apartment.setArea(20.0 + random.nextInt(21));
                    apartment.setRoomNumber("1");
                } else {
                    apartment.setType(ApartmentType.STANDARD);
                    apartment.setArea(45.0 + random.nextInt(46));
                    apartment.setRoomNumber(String.valueOf(2 + random.nextInt(2)));
                }

                apartments.add(apartment);
            }
        }

        apartmentRepository.saveAll(apartments);
        log.info("Created {} demo apartments.", apartments.size());
    }
}
