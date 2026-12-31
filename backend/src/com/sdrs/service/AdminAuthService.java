package com.sdrs.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

 


 
public class AdminAuthService {
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final long LOCKOUT_MILLIS = 60_000L;

    private final Path envFilePath;
    private int failedAttempts = 0;
    private long lockoutUntilMillis = 0L;

    public AdminAuthService() {
        this(Path.of(".env"));
    }

    public AdminAuthService(Path envFilePath) {
        this.envFilePath = envFilePath;
    }

    public synchronized boolean isLockedOut() {
        if (lockoutUntilMillis <= 0L) return false;
        long now = System.currentTimeMillis();
        if (now >= lockoutUntilMillis) {
            lockoutUntilMillis = 0L;
            failedAttempts = 0;
            return false;
        }
        return true;
    }

    public synchronized long getRemainingLockoutSeconds() {
        if (!isLockedOut()) return 0L;
        long diff = lockoutUntilMillis - System.currentTimeMillis();
        return Math.max(1L, (diff + 999L) / 1000L);
    }

    public synchronized int getFailedAttempts() {
        return failedAttempts;
    }

    public synchronized AuthResult authenticate(String username, char[] password) {
        if (isLockedOut()) {
            return new AuthResult(false, "Too many failed login attempts. Try again in "
                    + getRemainingLockoutSeconds() + "s.", true, 0);
        }

        Map<String, String> fileSettings = readEnvironmentFile();
        String configuredUsername = configuredSetting("SDRS_ADMIN_USERNAME", fileSettings);
        String configuredPassword = configuredSetting("SDRS_ADMIN_PASSWORD", fileSettings);
        if (configuredUsername == null || configuredUsername.isBlank()
                || configuredPassword == null || configuredPassword.isEmpty()) {
            throw new IllegalStateException(
                    "Admin login is not configured. Add SDRS_ADMIN_USERNAME and SDRS_ADMIN_PASSWORD to the project .env file.");
        }

        String suppliedUser = username == null ? "" : username.trim();
        char[] suppliedPass = password == null ? new char[0] : password;
        boolean userMatch = constantTimeEquals(configuredUsername, suppliedUser);
        boolean passMatch = constantTimeEquals(configuredPassword, suppliedPass);

        if (userMatch && passMatch) {
            failedAttempts = 0;
            lockoutUntilMillis = 0L;
            return new AuthResult(true, "Signed in.", false, MAX_FAILED_ATTEMPTS);
        }

        failedAttempts++;
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            lockoutUntilMillis = System.currentTimeMillis() + LOCKOUT_MILLIS;
            return new AuthResult(false,
                    "Account temporarily locked for " + (LOCKOUT_MILLIS / 1000L) + "s after "
                            + MAX_FAILED_ATTEMPTS + " failed attempts.",
                    true, 0);
        }

        int remaining = MAX_FAILED_ATTEMPTS - failedAttempts;
        return new AuthResult(false,
                "Invalid username or password (" + remaining + " attempt(s) remaining).",
                false, remaining);
    }

    public Map<String, String> readEnvironmentFile() {
        if (envFilePath == null || !Files.exists(envFilePath)) {
            return Map.of();
        }
        Map<String, String> settings = new LinkedHashMap<>();
        try {
            List<String> lines = Files.readAllLines(envFilePath, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int separator = line.indexOf('=');
                if (separator <= 0) {
                    throw new IllegalStateException(
                            "Invalid .env entry on line " + (i + 1) + ". Use KEY=value.");
                }
                String key = line.substring(0, separator).trim();
                String value = line.substring(separator + 1).trim();
                if (value.length() >= 2
                        && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                }
                settings.put(key, value);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the project .env file.", e);
        }
        return settings;
    }

    private String configuredSetting(String key, Map<String, String> fileSettings) {
        String environmentValue = System.getenv(key);
        if (environmentValue != null && !environmentValue.isBlank()) {
            return environmentValue;
        }
        return fileSettings.get(key);
    }

    private static boolean constantTimeEquals(String expected, String supplied) {
        return constantTimeEquals(expected, supplied.toCharArray());
    }

    private static boolean constantTimeEquals(String expected, char[] supplied) {
        int mismatch = expected.length() ^ supplied.length;
        int length = Math.max(expected.length(), supplied.length);
        for (int i = 0; i < length; i++) {
            char expectedChar = i < expected.length() ? expected.charAt(i) : 0;
            char suppliedChar = i < supplied.length ? supplied[i] : 0;
            mismatch |= expectedChar ^ suppliedChar;
        }
        return mismatch == 0;
    }

    public record AuthResult(boolean authenticated, String message, boolean lockedOut, int remainingAttempts) {}
}
