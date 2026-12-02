package com.example.demo.repository;

import com.example.demo.entity.User;
import com.example.demo.security.AccountPrincipal;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    User findByName(String name);
    boolean existsByName(String name);
    boolean existsByResidentId(Long residentId);
    List<User> findByRole(String role);
    List<User> findAllByResidentIdIn(List<Long> residentIds);
    List<User> findByActivation(Boolean activation);

    @Query("""
            SELECT new com.example.demo.security.AccountPrincipal(u.id, u.residentId, u.name, u.role, u.activation)
            FROM User u WHERE u.name = :name
            """)
    List<AccountPrincipal> findAccountPrincipals(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.role = 'ADMIN' AND u.activation = true ORDER BY u.id")
    List<User> lockActiveAdmins();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> lockAccount(Long id);
}
