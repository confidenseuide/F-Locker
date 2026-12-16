package f.locker;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.widget.EditText;

import java.nio.CharBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class SecurityPrefs {
    private static final String PREFS_NAME = "locker_security_prefs";
    private static final String KEY_MAIN_HASH = "main_password_hash";
    private static final String KEY_DURESS_HASHES = "duress_password_hashes";

    private static final String SEP = ":";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final int ITERATIONS = Math.max(70_000, android.os.Build.VERSION.SDK_INT * 3_000);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private static SharedPreferences getPrefs(Context context) {
        Context storageContext = context.createDeviceProtectedStorageContext();
        return storageContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static char[] readChars(EditText field) {
        Editable e = field.getText();
        char[] out = new char[e.length()];
        e.getChars(0, out.length, out, 0);
        return out;
    }

    public static void clearField(EditText field) {
        Editable e = field.getText();
        int len = e.length();
        if (len > 0) e.replace(0, len, CharBuffer.wrap(new char[len]));
        e.clear();
    }

    public static void wipe(char[] data) {
        if (data != null) Arrays.fill(data, '\0');
    }

    private static void wipe(byte[] data) {
        if (data != null) Arrays.fill(data, (byte) 0);
    }

    public static boolean isBlank(char[] data) {
        for (char c : data) {
            if (!Character.isWhitespace(c)) return false;
        }
        return true;
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new RuntimeException("PBKDF2 not available", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static String createEntry(char[] password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(password, salt, ITERATIONS);
        try {
            return ITERATIONS + SEP + toHex(salt) + SEP + toHex(hash);
        } finally {
            wipe(hash);
        }
    }

    private static boolean matches(String entry, char[] password) {
        String[] parts = entry.split(SEP);
        if (parts.length != 3) return false;
        byte[] expected = null;
        byte[] actual = null;
        try {
            int iterations = Integer.parseInt(parts[0]);
            byte[] salt = fromHex(parts[1]);
            expected = fromHex(parts[2]);
            actual = pbkdf2(password, salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        } finally {
            wipe(expected);
            wipe(actual);
        }
    }

    private static String toHex(byte[] bytes) {
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            out[i * 2] = HEX[(bytes[i] >> 4) & 0xF];
            out[i * 2 + 1] = HEX[bytes[i] & 0xF];
        }
        return new String(out);
    }

    private static byte[] fromHex(String s) {
        if (s.length() % 2 != 0) throw new IllegalArgumentException("odd hex length");
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) {
            int hi = Character.digit(s.charAt(i * 2), 16);
            int lo = Character.digit(s.charAt(i * 2 + 1), 16);
            if (hi < 0 || lo < 0) throw new IllegalArgumentException("bad hex");
            out[i] = (byte) ((hi << 4) | lo);
        }
        return out;
    }

    public static void setMainPassword(Context context, char[] password) {
        if (password == null || isBlank(password)) {
            throw new IllegalArgumentException("Password cannot be blank");
        }
        getPrefs(context).edit().putString(KEY_MAIN_HASH, createEntry(password)).apply();
    }

    public static boolean isMainPasswordValid(Context context, char[] password) {
        if (password == null || isBlank(password)) return false;
        String saved = getPrefs(context).getString(KEY_MAIN_HASH, null);
        if (saved == null) return false;
        return matches(saved, password);
    }

    public static boolean hasMainPassword(Context context) {
        return getPrefs(context).contains(KEY_MAIN_HASH);
    }

    public static void addDuressPassword(Context context, char[] password) {
        if (isDuressPasswordValid(context, password)) return;
        if (password == null || isBlank(password)) {
            throw new IllegalArgumentException("Password cannot be blank");
        }
        SharedPreferences prefs = getPrefs(context);
        Set<String> updated = new HashSet<>(prefs.getStringSet(KEY_DURESS_HASHES, new HashSet<>()));
        updated.add(createEntry(password));
        prefs.edit().putStringSet(KEY_DURESS_HASHES, updated).apply();
    }

    public static void removeDuressHash(Context context, String hash) {
        SharedPreferences prefs = getPrefs(context);
        Set<String> updated = new HashSet<>(prefs.getStringSet(KEY_DURESS_HASHES, new HashSet<>()));
        updated.remove(hash);
        prefs.edit().putStringSet(KEY_DURESS_HASHES, updated).apply();
    }

    public static List<String> getDuressHashes(Context context) {
        Set<String> saved = getPrefs(context).getStringSet(KEY_DURESS_HASHES, new HashSet<>());
        List<String> list = new ArrayList<>(saved);
        Collections.sort(list);
        return list;
    }

    public static boolean isDuressPasswordValid(Context context, char[] password) {
        if (password == null || isBlank(password)) return false;    
        Set<String> saved = getPrefs(context).getStringSet(KEY_DURESS_HASHES, new HashSet<>());
        for (String entry : saved) {
            if (matches(entry, password)) return true;
        }
        return false;
    }
}
