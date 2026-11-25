package com.ctms.domain.user.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.infrastructure.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final StorageService storageService;

    @Transactional
    public User createUser(String email, String rawPassword, String name, Role role) {
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(rawPassword))
                .name(name)
                .role(role)
                .roleOverride(role)   // 로컬 계정은 자동 역할이 없으니 관리자가 준 역할이 곧 지정 역할
                .isActive(true)
                .build();
        return userRepository.save(user);
    }

    /** 관리자 수정 — 역할만 바꾼다. 이름은 portal 에서 로그인 때 들어오므로 바꾸지 않는다 */
    @Transactional
    public User updateUser(Long userId, Role role) {
        User user = getById(userId);
        user.changeRole(role);
        return user;
    }

    @Transactional
    public void deactivate(Long userId) {
        getById(userId).deactivate();
    }

    @Transactional
    public void activate(Long userId) {
        getById(userId).activate();
    }

    @Transactional
    public void uploadSignature(Long userId, MultipartFile file) {
        User user = getById(userId);
        String path = storageService.store(file, "signatures/" + userId);
        user.updateSigImagePath(path);
    }

    @Transactional(readOnly = true)
    public List<User> getAll() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<User> getUsersByRole(Role role) {
        return userRepository.findByRole(role);
    }

    /** 배정용 — 활성 사용자만 */
    @Transactional(readOnly = true)
    public List<User> getActiveUsersByRole(Role role) {
        return userRepository.findByRoleAndIsActive(role, true);
    }

    /** 배정용 — 활성 PM·CRA */
    @Transactional(readOnly = true)
    public List<User> getAssignableUsers() {
        return userRepository.findByRoleInAndIsActive(List.of(Role.PM, Role.CRA), true);
    }

    @Transactional(readOnly = true)
    public User getById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }
}
