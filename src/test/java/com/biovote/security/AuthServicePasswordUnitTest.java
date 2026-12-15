package com.biovote.security;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.config.BioVoteProperties;
import com.biovote.config.DataSeeder;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.organization.service.OrganizationService;
import com.biovote.security.dto.ChangePasswordRequest;
import com.biovote.security.service.AuthService;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.repository.VoterProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServicePasswordUnitTest {

    @Mock private UserRepository userRepository;
    @Mock private OrganizationService organizationService;
    @Mock private OrganizationMembershipRepository membershipRepository;
    @Mock private VoterProfileRepository voterProfileRepository;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private SecurityContextRepository securityContextRepository;
    @Mock private AuditService auditService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        authService = new AuthService(
                userRepository,
                organizationService,
                membershipRepository,
                voterProfileRepository,
                passwordEncoder,
                authenticationManager,
                securityContextRepository,
                auditService
        );
    }

    @Test
    void changePasswordUpdatesHashAndAuditsOnValidRequest() throws Exception {
        User admin = new User(
                "Platform Super Administrator",
                "superadmin@biovote.edu",
                passwordEncoder.encode("CurrentPass@123"),
                null,
                Role.SUPER_ADMIN,
                AccountStatus.ACTIVE
        );
        ReflectionTestUtils.setField(admin, "id", 1L);
        BioVoteUserPrincipal principal = new BioVoteUserPrincipal(
                1L, admin.getFullName(), admin.getEmail(), admin.getPasswordHash(),
                Role.SUPER_ADMIN, AccountStatus.ACTIVE, null, null, null);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        authService.changePassword(
                principal,
                new ChangePasswordRequest("CurrentPass@123", "StrongNewPass@99", "StrongNewPass@99"),
                null,
                null
        );

        assertThat(passwordEncoder.matches("StrongNewPass@99", admin.getPasswordHash())).isTrue();
        verify(userRepository).save(admin);
        verify(auditService).record(eq(1L), eq(null), eq("superadmin@biovote.edu"),
                eq("PASSWORD_CHANGED"), eq("USER"), eq("1"), eq(AuditOutcome.SUCCESS), any());
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        User admin = new User(
                "Platform Super Administrator",
                "superadmin@biovote.edu",
                passwordEncoder.encode("CurrentPass@123"),
                null,
                Role.SUPER_ADMIN,
                AccountStatus.ACTIVE
        );
        ReflectionTestUtils.setField(admin, "id", 1L);
        BioVoteUserPrincipal principal = new BioVoteUserPrincipal(
                1L, admin.getFullName(), admin.getEmail(), admin.getPasswordHash(),
                Role.SUPER_ADMIN, AccountStatus.ACTIVE, null, null, null);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> authService.changePassword(
                principal,
                new ChangePasswordRequest("WrongPass@123", "StrongNewPass@99", "StrongNewPass@99"),
                null,
                null
        )).isInstanceOf(BusinessRuleException.class);

        verify(userRepository, never()).save(any());
        verify(auditService).recordDetached(eq(1L), eq(null), eq("superadmin@biovote.edu"),
                eq("PASSWORD_CHANGE_FAILED"), eq("USER"), eq("1"), eq(AuditOutcome.FAILURE), any());
    }

    @Test
    void dataSeederSkipsBootstrapWhenSuperAdminPasswordIsBlank() {
        BioVoteProperties props = new BioVoteProperties();
        props.getSeed().setEnabled(true);
        props.getSeed().setSuperAdminPassword(" ");

        when(userRepository.countByRole(Role.SUPER_ADMIN)).thenReturn(0L);

        DataSeeder seeder = new DataSeeder(props, userRepository, passwordEncoder);
        seeder.run();

        verify(userRepository, never()).save(any());
    }
}
