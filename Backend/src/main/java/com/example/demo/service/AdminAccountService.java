package com.example.demo.service;

import com.example.demo.dto.ManualUserDTO;
import com.example.demo.dto.ResidentDTO;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.enums.ResidentStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AdminAccountService {
    private final UserRepository users;
    private final ResidentRepository residents;
    private final UserService userService;
    private final ApartmentService apartments;
    private final String administratorUsername;

    public AdminAccountService(UserRepository users, ResidentRepository residents, UserService userService,
                               ApartmentService apartments,
                               @Value("${app.admin.username:admin}") String administratorUsername) {
        this.users = users;
        this.residents = residents;
        this.userService = userService;
        this.apartments = apartments;
        this.administratorUsername = administratorUsername;
    }

    @Transactional(readOnly = true)
    public List<AccountView> list(AccountPrincipal actor, String query, Boolean active) {
        var accounts = users.findAll();
        var residentIds = accounts.stream().map(User::getResidentId).filter(Objects::nonNull).distinct().toList();
        var profiles = residents.findAllById(residentIds).stream()
                .collect(Collectors.toMap(Resident::getId, Function.identity()));
        String needle = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return accounts.stream()
                .filter(user -> active == null || user.isActivation() == active)
                .map(user -> view(actor, user, profiles.get(user.getResidentId())))
                .filter(user -> needle.isEmpty() || contains(user.name(), needle)
                        || contains(user.fullName(), needle) || contains(user.email(), needle))
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountView get(AccountPrincipal actor, Long id) {
        User account = users.findById(id).orElseThrow(AdminAccountService::notFound);
        return view(actor, account, resident(account));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void add(AccountPrincipal actor, ManualUserDTO request) {
        lockAndCheckActor(actor);
        if ("ADMIN".equals(request.getRole()) && !canManageAdmins(actor)) {
            throw forbidden();
        }
        userService.addUser(request);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setActive(AccountPrincipal actor, List<Long> ids, boolean activate) {
        var admins = lockAndCheckActor(actor);
        var targets = ids.stream().distinct().sorted().map(id -> lockEditable(actor, id)).toList();
        long disablingAdmins = targets.stream().filter(User::isActivation)
                .filter(user -> "ADMIN".equals(user.getRole())).count();
        if (!activate && admins.size() - disablingAdmins < 1) {
            throw lastAdmin();
        }
        targets.forEach(user -> user.setActivation(activate));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void edit(AccountPrincipal actor, Long id, ResidentDTO request) {
        var admins = lockAndCheckActor(actor);
        var target = lockEditable(actor, id);
        String role = request.getRole();
        if (role != null && !role.equals(target.getRole())) {
            if (!canManageAdmins(actor)) {
                throw forbidden();
            }
            if (target.isActivation() && "ADMIN".equals(target.getRole()) && admins.size() == 1) {
                throw lastAdmin();
            }
            target.setRole(role);
        }

        Resident resident = resident(target);
        if (resident == null) {
            return;
        }
        if (request.getApartmentNumbers() != null) {
            apartments.updateResident(resident, request);
        }
        if (request.getFullName() != null && !request.getFullName().isBlank()) {
            resident.setFullName(request.getFullName());
        }
        if (request.getAge() != null) {
            resident.setAge(request.getAge());
        }
        if (request.getPhone() != null) {
            resident.setPhone(request.getPhone());
        }
        if (request.getStatus() != null) {
            resident.setStatus(request.getStatus());
        }
    }

    private List<User> lockAndCheckActor(AccountPrincipal actor) {
        var admins = users.lockActiveAdmins();
        if (admins.stream().noneMatch(admin -> admin.getId().equals(actor.userId()))) {
            throw forbidden();
        }
        return admins;
    }

    private User lockEditable(AccountPrincipal actor, Long id) {
        User target = users.lockAccount(id).orElseThrow(AdminAccountService::notFound);
        if (!canEdit(actor, target)) {
            throw forbidden();
        }
        return target;
    }

    private boolean canEdit(AccountPrincipal actor, User target) {
        return !actor.userId().equals(target.getId())
                && (!"ADMIN".equals(target.getRole()) || canManageAdmins(actor));
    }

    private boolean canManageAdmins(AccountPrincipal actor) {
        return administratorUsername.equals(actor.username());
    }

    private Resident resident(User user) {
        return user.getResidentId() == null ? null : residents.findById(user.getResidentId()).orElse(null);
    }

    private AccountView view(AccountPrincipal actor, User user, Resident resident) {
        return new AccountView(user.getId(), user.getName(), user.getRole(), user.isActivation(),
                canEdit(actor, user), canManageAdmins(actor),
                resident == null ? null : resident.getFullName(), resident == null ? null : resident.getAge(),
                resident == null ? null : resident.getPhone(), resident == null ? null : resident.getEmail(),
                resident == null ? Set.of() : resident.getApartmentNumbers(), resident == null ? null : resident.getStatus());
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Account action is not allowed.");
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found.");
    }

    private static ResponseStatusException lastAdmin() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "At least one active admin is required.");
    }

    public record AccountView(Long id, String name, String role, boolean activation, boolean canEdit,
                              boolean canManageAdmins, String fullName, Long age, String phone, String email,
                              Set<String> apartmentNumbers, ResidentStatus status) {}
}
