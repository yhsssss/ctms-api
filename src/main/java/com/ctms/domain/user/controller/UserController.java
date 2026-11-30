package com.ctms.domain.user.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.controller.AuthController.TokenResponse;
import com.ctms.domain.user.service.AuthService;
import com.ctms.domain.user.service.UserService;
import com.ctms.infrastructure.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;
    private final StudyRepository studyRepository;

    @PostMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        User user = userService.createUser(request.email(), request.password(), request.name(), request.role());
        return ApiResponse.ok(UserResponse.from(user));
    }

    @PutMapping("/admin/users/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserResponse> updateUser(@PathVariable Long userId,
                                                @Valid @RequestBody UpdateUserRequest request) {
        User user = userService.updateUser(userId, request.role());
        return ApiResponse.ok(UserResponse.from(user));
    }

    @PostMapping("/admin/users/{userId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> deactivate(@PathVariable Long userId) {
        userService.deactivate(userId);
        return ApiResponse.ok();
    }

    @PostMapping("/admin/users/{userId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> activate(@PathVariable Long userId) {
        userService.activate(userId);
        return ApiResponse.ok();
    }

    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<UserResponse>> getUsersByRole(@RequestParam(required = false) Role role) {
        List<User> users = role != null ? userService.getUsersByRole(role) : userService.getAll();
        return ApiResponse.ok(users.stream().map(UserResponse::from).toList());
    }

    /** 배정 화면용 — 활성 사용자만 */
    @GetMapping("/users")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<List<UserResponse>> getUsersByRoleForAssignment(
            @RequestParam(required = false) Role role) {
        List<User> users = role != null
                ? userService.getActiveUsersByRole(role)
                : userService.getAssignableUsers();
        return ApiResponse.ok(users.stream().map(UserResponse::from).toList());
    }

    @GetMapping("/users/me")
    public ApiResponse<MeResponse> getMe(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userService.getById(principal.getId());
        return ApiResponse.ok(new MeResponse(UserResponse.from(user),
                !studyRepository.findIdsByIpMonitorId(user.getId()).isEmpty()));
    }

    /**
     * 본인 정보 — 사용자 필드에 더해, 어느 스터디든 IP Monitor 로 지정돼 있는지.
     * 화면이 IP Monitoring Reports 메뉴를 보일지 정하는 데 씀 (IP Monitor 는 역할과 무관)
     */
    public record MeResponse(Long id, String email, String name, Role role,
                             Role autoRole, Role roleOverride,
                             String portalRole, String jobTitle, boolean isActive,
                             boolean ipMonitor) {
        MeResponse(UserResponse u, boolean ipMonitor) {
            this(u.id(), u.email(), u.name(), u.role(), u.autoRole(), u.roleOverride(),
                    u.portalRole(), u.jobTitle(), u.isActive(), ipMonitor);
        }
    }

    /**
     * 본인 비밀번호 변경. portal 계정이면 portal 의 비밀번호가 바뀐다.
     * 다른 기기의 로그인은 끊기고, 이 요청에는 새 토큰을 돌려준다 — 프론트는 저장된 토큰을 바꿔 끼울 것
     */
    @PutMapping("/users/me/password")
    public ApiResponse<TokenResponse> changePassword(@AuthenticationPrincipal UserPrincipal principal,
                                                     @Valid @RequestBody ChangePasswordRequest request) {
        String token = authService.changePassword(principal.getId(), request.currentPassword(), request.newPassword());
        return ApiResponse.ok(new TokenResponse(token));
    }

    /** 리포트 PDF 서명 — 작성한 CRA(Prepared by)와 승인한 PD(Approved by) */
    @PostMapping(value = "/users/me/signature", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('PM', 'CRA')")
    public ApiResponse<Void> uploadSignature(@AuthenticationPrincipal UserPrincipal principal,
                                             @RequestParam MultipartFile file) {
        userService.uploadSignature(principal.getId(), file);
        return ApiResponse.ok();
    }

    /** role 은 null 허용 */
    public record CreateUserRequest(
            @Email @NotBlank String email,
            @NotBlank String password,
            @NotBlank String name,
            Role role) {}

    /**
     * role: 바로 실제 역할이 된다. portal 자동 역할과 같으면 관리자 지정은 남기지 않고(null), 다르면 관리자 지정.
     * null 이면 지정을 지워 자동 역할로 (로컬 계정은 역할 없음).
     * name: 받아도 무시한다 — 이름은 portal 에서 로그인 때 맞춘다 (2026-11-25, 예전 화면이 보내도 오류 없게 남겨 둠)
     */
    public record UpdateUserRequest(String name, Role role) {}

    /** 8자 이상 — 프론트 사용자 생성 화면과 같은 기준 */
    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100) String newPassword) {}

    /** role = 실제 권한. autoRole = portal 매핑 결과, roleOverride = 관리자 지정 (없으면 null) */
    public record UserResponse(Long id, String email, String name, Role role,
                               Role autoRole, Role roleOverride,
                               String portalRole, String jobTitle, boolean isActive) {
        static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getEmail(), u.getName(), u.getRole(),
                    u.getAutoRole(), u.getRoleOverride(),
                    u.getPortalRole(), u.getJobTitle(), u.isActive());
        }
    }
}
