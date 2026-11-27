package com.yaz.youthconnect.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Reads and writes Django's default password hash format:
 * {@code pbkdf2_sha256$<iterations>$<salt>$<base64 hash>}.
 *
 * <p>This lets the Java app log in users that were created by the Django app
 * (and vice versa) while both share the same users_user table.
 */
public class DjangoPasswordEncoder implements PasswordEncoder {

    private static final String ALGORITHM = "pbkdf2_sha256";
    /** Django 3.2's default iteration count. */
    private static final int ITERATIONS = 260_000;
    private static final String SALT_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public String encode(CharSequence rawPassword) {
        String salt = randomSalt(22);
        String hash = pbkdf2(rawPassword.toString(), salt, ITERATIONS);
        return ALGORITHM + "$" + ITERATIONS + "$" + salt + "$" + hash;
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null || encodedPassword.startsWith("!")) {
            return false; // "!" prefix = Django's unusable password
        }
        String[] parts = encodedPassword.split("\\$", 4);
        if (parts.length != 4 || !ALGORITHM.equals(parts[0])) {
            return false;
        }
        int iterations;
        try {
            iterations = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return false;
        }
        String expected = pbkdf2(rawPassword.toString(), parts[2], iterations);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                parts[3].getBytes(StandardCharsets.UTF_8));
    }

    private static String pbkdf2(String password, String salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt.getBytes(StandardCharsets.UTF_8),
                    iterations, 256);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new IllegalStateException("PBKDF2 not available", e);
        }
    }

    private static String randomSalt(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(SALT_CHARS.charAt(RANDOM.nextInt(SALT_CHARS.length())));
        }
        return sb.toString();
    }
}
