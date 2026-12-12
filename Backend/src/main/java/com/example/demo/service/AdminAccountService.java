package com.example.demo.service;

import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.enums.ResidentStatus;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.validation.BusinessInput;
import org.springframework.security.crypto.password.PasswordEncoder;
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
import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class AdminAccountService {
    private final UserRepository users;
    private final ResidentRepository residents;
    private final PasswordEncoder passwords;
    private final MembershipRepository memberships;
    private final SystemResident systemResident;
    private final String administratorUsername;

    public AdminAccountService(UserRepository users, ResidentRepository residents, PasswordEncoder passwords,
                               MembershipRepository memberships, SystemResident systemResident,
                               @Value("${app.admin.username:admin}") String administratorUsername) {
        this.users = users;
        this.residents = residents;
        this.passwords = passwords;
        this.memberships = memberships;
        this.systemResident = systemResident;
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
    public void add(AccountPrincipal actor, Long residentId, String rawUsername, String password, String role) {
        lockAndCheckActor(actor);
        if ("ADMIN".equals(role) && !canManageAdmins(actor)) {
            throw forbidden();
        }
        systemResident.requireResident(residentId);
        residents.lockRegistrationProfile(residentId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ nhân khẩu."));
        if (users.existsByResidentId(residentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nhân khẩu đã có tài khoản.");
        }
        String username = BusinessInput.code(rawUsername, BusinessInput.USERNAME, 255,
                "Tên đăng nhập chỉ gồm chữ, số, dấu chấm, gạch ngang hoặc gạch dưới.");
        if (administratorUsername.equalsIgnoreCase(username) || users.existsByName(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tên đăng nhập đã được sử dụng.");
        }
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu vượt giới hạn cho phép.");
        }
        User user = new User();
        user.setName(username);
        user.setResidentId(residentId);
        user.setPassword(passwords.encode(password));
        user.setRole(role);
        users.saveAndFlush(user);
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
    public void edit(AccountPrincipal actor, Long id, String role) {
        var admins = lockAndCheckActor(actor);
        var target = lockEditable(actor, id);
        if (role != null && !role.equals(target.getRole())) {
            if (!canManageAdmins(actor)) {
                throw forbidden();
            }
            if (target.isActivation() && "ADMIN".equals(target.getRole()) && admins.size() == 1) {
                throw lastAdmin();
            }
            target.setRole(role);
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
        return !actor.userId().equals(target.getId()) && !administratorUsername.equalsIgnoreCase(target.getName())
                && (!"ADMIN".equals(target.getRole()) || canManageAdmins(actor));
    }

    private boolean canManageAdmins(AccountPrincipal actor) {
        return administratorUsername.equals(actor.username());
    }

    private Resident resident(User user) {
        return user.getResidentId() == null ? null : residents.findById(user.getResidentId()).orElse(null);
    }

    private AccountView view(AccountPrincipal actor, User user, Resident resident) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        Long age = null;
        Set<String> apartmentNumbers = Set.of();
        if (resident != null) {
            age = ResidentAccountAccess.age(resident);
            apartmentNumbers = memberships.findCurrentAccess(resident.getId(), today).stream()
                    .map(MembershipRepository.ResidenceAccess::getApartmentNumber).collect(Collectors.toSet());
        }
        return new AccountView(user.getId(), user.getName(), user.getRole(), user.isActivation(),
                canEdit(actor, user), canManageAdmins(actor),
                resident == null ? null : resident.getFullName(), age,
                resident == null ? null : resident.getPhone(), resident == null ? null : resident.getEmail(),
                apartmentNumbers, resident == null ? null : resident.getStatus());
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này.");
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản.");
    }

    private static ResponseStatusException lastAdmin() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Cần duy trì ít nhất một quản trị viên đang hoạt động.");
    }

    public record AccountView(Long id, String name, String role, boolean activation, boolean canEdit,
                              boolean canManageAdmins, String fullName, Long age, String phone, String email,
                              Set<String> apartmentNumbers, ResidentStatus status) {}
}
