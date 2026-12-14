package com.mousamart.identityservice.service;

import com.mousamart.identityservice.dto.AuthDtos.*;
import com.mousamart.identityservice.entity.Account;
import com.mousamart.identityservice.entity.RefreshToken;
import com.mousamart.identityservice.entity.Role;
import com.mousamart.identityservice.exception.InvalidRefreshTokenException;
import com.mousamart.identityservice.repository.AccountRepository;
import com.mousamart.identityservice.repository.RefreshTokenRepository;
import com.mousamart.identityservice.repository.RoleRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            AccountRepository accountRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.accountRepository = accountRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // =========================
    // REGISTER
    // =========================

    @Transactional
    public AuthResponse register(RegisterRequest request) {

        String email = normalizeEmail(request.email());

        if (accountRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already registered"
            );
        }

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(() -> new IllegalStateException(
                        "CUSTOMER role is missing"
                ));

        String passwordHash =
                passwordEncoder.encode(request.password());

        Account account = new Account(email, passwordHash);

        account.getRoles().add(customerRole);

        Account savedAccount =
                accountRepository.save(account);

        return createTokenResponse(savedAccount);
    }

    // =========================
    // LOGIN
    // =========================

    @Transactional
    public AuthResponse login(LoginRequest request) {

        String email = normalizeEmail(request.email());

        Account account = accountRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password"
                ));

        if (!passwordEncoder.matches(
                request.password(),
                account.getPasswordHash())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        if (!Boolean.TRUE.equals(account.getEnabled())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Account is disabled"
            );
        }

        return createTokenResponse(account);
    }

    // =========================
    // REFRESH TOKEN
    // =========================

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthResponse refresh(String rawRefreshToken) {

        String tokenHash =
                jwtService.hashRefreshToken(rawRefreshToken);

        RefreshToken oldToken = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidRefreshTokenException(
                        "Refresh token is invalid"
                ));

        // Token reuse detection
        if (oldToken.getRevokedAt() != null) {

            revokeTokenFamily(oldToken.getTokenFamily());

            throw new InvalidRefreshTokenException(
                    "Refresh token reuse detected. Token family revoked."
            );
        }

        if (oldToken.getExpiresAt().isBefore(LocalDateTime.now())) {

            oldToken.setRevokedAt(LocalDateTime.now());

            throw new InvalidRefreshTokenException(
                    "Refresh token has expired"
            );
        }

        Account account = oldToken.getAccount();

        if (!Boolean.TRUE.equals(account.getEnabled())) {

            revokeTokenFamily(oldToken.getTokenFamily());

            throw new InvalidRefreshTokenException(
                    "Account is disabled"
            );
        }

        // Generate new refresh token
        String newRawToken = jwtService.generateRefreshToken();

        String newHash =
                jwtService.hashRefreshToken(newRawToken);

        RefreshToken replacement = new RefreshToken(
                account,
                newHash,
                oldToken.getTokenFamily(),
                LocalDateTime.now().plusDays(
                        jwtService.getRefreshTokenExpirationDays()
                )
        );

        RefreshToken savedReplacement =
                refreshTokenRepository.save(replacement);

        // Revoke old token and link it to the replacement
        oldToken.setRevokedAt(LocalDateTime.now());

        oldToken.setReplacedByTokenId(
                savedReplacement.getId()
        );

        return new AuthResponse(
                account.getId(),
                account.getEmail(),
                getRoles(account),
                jwtService.generateAccessToken(account),
                newRawToken,
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds()
        );
    }

    // =========================
    // LOGOUT
    // =========================

    @Transactional
    public MessageResponse logout(String rawRefreshToken) {

        String tokenHash =
                jwtService.hashRefreshToken(rawRefreshToken);

        refreshTokenRepository.findByTokenHash(tokenHash)
                .ifPresent(token -> {

                    if (token.getRevokedAt() == null) {
                        token.setRevokedAt(LocalDateTime.now());
                    }
                });

        return new MessageResponse("Logged out successfully");
    }

    // =========================
    // HELPERS
    // =========================

    private AuthResponse createTokenResponse(Account account) {

        String rawRefreshToken =
                jwtService.generateRefreshToken();

        String tokenHash =
                jwtService.hashRefreshToken(rawRefreshToken);

        String tokenFamily =
                jwtService.generateTokenFamily();

        RefreshToken refreshToken = new RefreshToken(
                account,
                tokenHash,
                tokenFamily,
                LocalDateTime.now().plusDays(
                        jwtService.getRefreshTokenExpirationDays()
                )
        );

        refreshTokenRepository.save(refreshToken);

        String accessToken =
                jwtService.generateAccessToken(account);

        return new AuthResponse(
                account.getId(),
                account.getEmail(),
                getRoles(account),
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds()
        );
    }

    private void revokeTokenFamily(String tokenFamily) {

        List<RefreshToken> familyTokens =
                refreshTokenRepository.findAllByTokenFamily(tokenFamily);

        LocalDateTime now = LocalDateTime.now();

        familyTokens.forEach(token -> {

            if (token.getRevokedAt() == null) {
                token.setRevokedAt(now);
            }
        });
    }

    private List<String> getRoles(Account account) {

        return account.getRoles()
                .stream()
                .map(Role::getName)
                .sorted()
                .toList();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    // =========================
// GRANT SELLER ROLE
// =========================

    @Transactional
    public MessageResponse grantSellerRole(Long accountId) {

        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Account not found"
                ));

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow(() -> new IllegalStateException(
                        "SELLER role is missing"
                ));

        // Idempotent: adding an existing role changes nothing.
        if (account.getRoles().contains(sellerRole)) {
            return new MessageResponse(
                    "Account already has SELLER role"
            );
        }

        account.getRoles().add(sellerRole);

        accountRepository.save(account);

        return new MessageResponse(
                "SELLER role granted successfully"
        );
    }
}