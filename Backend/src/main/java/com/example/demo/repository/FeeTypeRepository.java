package com.example.demo.repository;

import com.example.demo.entity.FeeType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeTypeRepository extends JpaRepository<FeeType, String> {
}
