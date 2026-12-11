package com.easyessay.config;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

public class ScryptPasswordEncoder implements PasswordEncoder {

    private static final int N = 16384;
    private static final int R = 8;
    private static final int P = 1;
    private static final int KEY_LENGTH = 64;
    private static final int SALT_LENGTH = 16;

    @Override
    public String encode(CharSequence rawPassword) {
        byte[] saltBytes = new byte[SALT_LENGTH];
        new SecureRandom().nextBytes(saltBytes);
        String saltHex = bytesToHex(saltBytes);

        byte[] dk = scryptDerive(rawPassword.toString(), saltHex);
        return bytesToHex(dk) + "." + saltHex;
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (encodedPassword == null || !encodedPassword.contains(".")) {
            return false;
        }

        String[] parts = encodedPassword.split("\\.", -1);
        if (parts.length != 2) {
            return false;
        }

        String storedHash = parts[0];
        String saltHex = parts[1];

        byte[] dk = scryptDerive(rawPassword.toString(), saltHex);
        return bytesToHex(dk).equals(storedHash);
    }

    private byte[] scryptDerive(String password, String saltHex) {
        return org.bouncycastle.crypto.generators.SCrypt.generate(
                password.getBytes(StandardCharsets.UTF_8),
                saltHex.getBytes(StandardCharsets.UTF_8),
                N, R, P, KEY_LENGTH
        );
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
