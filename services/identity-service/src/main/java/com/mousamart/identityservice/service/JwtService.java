package com.mousamart.identityservice.service;

import com.mousamart.identityservice.config.JwtProperties;
import com.mousamart.identityservice.entity.Account;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class JwtService {

    private final JwtProperties properties;
    private final SecretKey signingKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public JwtService(JwtProperties properties) {
        this.properties = properties;

        byte[] keyBytes = Decoders.BASE64.decode(properties.getSecret());

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret must contain at least 256 bits"
            );
        }

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(Account account) {

        Instant now = Instant.now();

        List<String> roles = account.getRoles()
                .stream()
                .map(role -> role.getName())
                .toList();

        return Jwts.builder()
                .issuer("mousamart-identity")
                .subject(account.getId().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(
                        now.plusSeconds(
                                properties.getAccessTokenMinutes() * 60
                        )
                ))
                .claim("roles", roles)
                .signWith(signingKey)
                .compact();
    }

    public String generateRefreshToken() {

        byte[] randomBytes = new byte[64];

        secureRandom.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    public String hashRefreshToken(String token) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(java.nio.charset.StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Could not hash refresh token",
                    exception
            );
        }
    }

    public String generateTokenFamily() {
        return UUID.randomUUID().toString();
    }

    public long getAccessTokenExpirationSeconds() {
        return properties.getAccessTokenMinutes() * 60;
    }

    public long getRefreshTokenExpirationDays() {
        return properties.getRefreshTokenDays();
    }
}