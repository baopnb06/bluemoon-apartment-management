-- Observed MySQL 8.4 baseline. Runtime AUTO_INCREMENT counters are omitted.

CREATE TABLE `apartments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apartment_number` varchar(255) NOT NULL,
  `area` double DEFAULT NULL,
  `floor` int DEFAULT NULL,
  `room_number` varchar(255) NOT NULL,
  `status` enum('OCCUPIED','RENT','VACANT') DEFAULT NULL,
  `type` enum('KIOT','PENHOUSE','STANDARD') DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKqgb67vx6ttbuq684ebtioy3o9` (`apartment_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `apartment_fee_units` (
  `id` bigint NOT NULL,
  `apartment_price_per_m2` bigint NOT NULL,
  `car_parking_fee_by_hour` bigint NOT NULL,
  `car_parking_fee_by_month` bigint NOT NULL,
  `electricity_fee_per_kwh` bigint NOT NULL,
  `motorbike_parking_fee_by_hour` bigint NOT NULL,
  `motorbike_parking_fee_by_month` bigint NOT NULL,
  `service_fee_per_m2` bigint NOT NULL,
  `water_fee_per_m3` bigint NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `bills` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` double NOT NULL,
  `apartment_number` varchar(255) NOT NULL,
  `bill_type` enum('CONTRIBUTION','ELECTRICITY','FIXED_COST','OTHER','SERVICE_COST','WATER') NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `due_date` date DEFAULT NULL,
  `invoice_id` bigint DEFAULT NULL,
  `last_check_time` datetime(6) DEFAULT NULL,
  `payment_error` varchar(255) DEFAULT NULL,
  `payment_reference_code` varchar(255) DEFAULT NULL,
  `qr_code_url` varchar(255) DEFAULT NULL,
  `status` enum('PAID','UNPAID') NOT NULL,
  `transaction_id` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `residents` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `age` bigint DEFAULT NULL,
  `email` varchar(255) NOT NULL,
  `full_name` varchar(255) NOT NULL,
  `gender` varchar(255) DEFAULT NULL,
  `phone` varchar(255) DEFAULT NULL,
  `role` enum('ADMIN','RESIDENT') DEFAULT NULL,
  `status` enum('TAMTRU','TAMVANG','THUONGTRU') DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKfdbh184txvda5ox0fabw9lrdt` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activation` bit(1) NOT NULL,
  `date_created` varchar(255) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `password` varchar(255) DEFAULT NULL,
  `resident_id` bigint DEFAULT NULL,
  `role` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `manual_notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `message` varchar(255) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `linkapi` varchar(255) DEFAULT NULL,
  `link_header` varchar(255) DEFAULT NULL,
  `message` varchar(255) NOT NULL,
  `is_read` bit(1) NOT NULL,
  `resident_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKlaoqwvh0eka70mlkafetbmj3t` (`resident_id`),
  CONSTRAINT `FKlaoqwvh0eka70mlkafetbmj3t` FOREIGN KEY (`resident_id`) REFERENCES `residents` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `apartment_bills` (
  `apartment_id` bigint NOT NULL,
  `bill_id` bigint DEFAULT NULL,
  KEY `FKqkh6ngqpqle2ykesd0trfqrjw` (`apartment_id`),
  CONSTRAINT `FKqkh6ngqpqle2ykesd0trfqrjw` FOREIGN KEY (`apartment_id`) REFERENCES `apartments` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `apartment_residents` (
  `apartment_id` bigint NOT NULL,
  `resident_id` bigint DEFAULT NULL,
  KEY `FKgv284guyri02pnnubkhadqo1y` (`apartment_id`),
  CONSTRAINT `FKgv284guyri02pnnubkhadqo1y` FOREIGN KEY (`apartment_id`) REFERENCES `apartments` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `manual_notification_residents` (
  `manual_notification_id` bigint NOT NULL,
  `resident_id` bigint NOT NULL,
  KEY `FKjm8pvh2i6k8wa9a5rggms6kbb` (`resident_id`),
  KEY `FKgx9g072jivtvbm6uina2753aj` (`manual_notification_id`),
  CONSTRAINT `FKgx9g072jivtvbm6uina2753aj` FOREIGN KEY (`manual_notification_id`) REFERENCES `manual_notifications` (`id`),
  CONSTRAINT `FKjm8pvh2i6k8wa9a5rggms6kbb` FOREIGN KEY (`resident_id`) REFERENCES `residents` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `resident_apartment_numbers` (
  `resident_id` bigint NOT NULL,
  `apartment_number` varchar(255) DEFAULT NULL,
  KEY `FK7gv3msi69lgc4kyfuxvpj5hf0` (`resident_id`),
  CONSTRAINT `FK7gv3msi69lgc4kyfuxvpj5hf0` FOREIGN KEY (`resident_id`) REFERENCES `residents` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
