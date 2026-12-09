package com.example.demo.service;

import com.example.demo.dto.ManualUserDTO;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.AccountPrincipal;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;


import java.util.*;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ResidentRepository residentRepository;

    @Autowired
    private ApartmentService apartmentService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:admin}")
    private String administratorUsername;

    @Transactional
    public void addUser(ManualUserDTO request) {
        Resident resident = new Resident();
        resident.setFullName(request.getFullName());
        resident.setAge(request.getAge());
        resident.setPhone(request.getPhone());
        resident.setEmail(request.getEmail());
        resident.setApartmentNumbers(request.getApartmentNumbers());
        resident.setStatus(request.getStatus());
        residentRepository.save(resident);

        User user = new User();
        user.setResidentId(resident.getId()); // Lấy ID sau khi lưu
        user.setName(request.getName());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());
        userRepository.save(user);

        apartmentService.updateResident(resident);
    }

    public User save(User user) {
        return userRepository.save(user);
    }

    @Transactional
    public String changePassword(AccountPrincipal actor, String oldPassword, String newPassword) {
        User user = lockOwnAccount(actor);

        if (user == null) {
            return "error_user_not_found";
        }

        if (!matchesPassword(user, oldPassword)) {
            return "error_wrong_old_password";
        }

        if (oldPassword.equals(newPassword)) {
            return "error_password_unchanged";
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        return "success";
    }

    public boolean canChangeUsername(User account) {
        return account != null && account.isActivation() && "USER".equals(account.getRole())
                && Boolean.TRUE.equals(account.getIdentityEnforced()) && account.getVerifiedResidentId() != null;
    }

    @Transactional
    public String changeUsername(AccountPrincipal actor, String username, String currentPassword) {
        User user = lockOwnAccount(actor);
        if (!canChangeUsername(user)) {
            return "error_username_edit_forbidden";
        }
        if (!matchesPassword(user, currentPassword)) {
            return "error_wrong_old_password";
        }
        if (username.equals(user.getName())) {
            return "unchanged";
        }
        if (username.equalsIgnoreCase(administratorUsername) || userRepository.existsByNameAndIdNot(username, user.getId())) {
            return "error_username_unavailable";
        }
        user.setName(username);
        // Rotate the credential stamp even if the username is later changed back.
        user.setPassword(passwordEncoder.encode(currentPassword));
        userRepository.flush();
        return "success";
    }

    private User lockOwnAccount(AccountPrincipal actor) {
        return userRepository.lockAccount(actor.userId())
                .filter(user -> user.isActivation() && actor.username().equals(user.getName())
                        && actor.role().equals(user.getRole()))
                .orElse(null);
    }

    private boolean matchesPassword(User user, String password) {
        return user.getPassword() != null && passwordEncoder.matches(password, user.getPassword());
    }

    public User findById(Long id) {
        return userRepository.findById(id).orElse(null);
    }
    public List<User> findAllById(List<Long> ids) {
        return userRepository.findAllById(ids);
    }
    public User getUserByName(String username) {
        return userRepository.findByName(username);
    }

    public List<User> allUsers() {
        return userRepository.findAll();
    }

    public User findByName(String name) {
        return userRepository.findByName(name);
    }
}
