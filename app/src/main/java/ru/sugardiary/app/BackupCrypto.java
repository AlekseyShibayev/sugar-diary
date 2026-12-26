package ru.sugardiary.app;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Read/write helpers for the JSON backup format. Encryption is optional:
 * PBKDF2-HMAC-SHA256 derives a 256-bit key, AES-GCM protects the payload.
 */
final class BackupCrypto {

    private static final String FORMAT = "sugar-diary-backup";
    private static final int VERSION = 1;
    private static final int ITERATIONS = 120_000;
    private static final int KEY_BITS = 256;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private BackupCrypto() {
    }

    static final class ParsedEnvelope {
        final boolean encrypted;
        final String payload;
        final String raw;

        ParsedEnvelope(boolean encrypted, String payload, String raw) {
            this.encrypted = encrypted;
            this.payload = payload;
            this.raw = raw;
        }
    }

    static String buildPlainBackup(String payloadJson) throws JSONException {
        JSONObject envelope = new JSONObject();
        envelope.put("format", FORMAT);
        envelope.put("version", VERSION);
        envelope.put("encrypted", false);
        envelope.put("payload", new JSONObject(payloadJson));
        return envelope.toString();
    }

    static String encryptBackup(String payloadJson, String password) throws Exception {
        String payload = payloadJson;
        byte[] salt = randomBytes(SALT_BYTES);
        byte[] iv = randomBytes(IV_BYTES);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] ciphertext = cipher.doFinal(payload.getBytes(StandardCharsets.UTF_8));

        JSONObject envelope = new JSONObject();
        envelope.put("format", FORMAT);
        envelope.put("version", VERSION);
        envelope.put("encrypted", true);
        envelope.put("salt", Base64.encodeToString(salt, Base64.NO_WRAP));
        envelope.put("iv", Base64.encodeToString(iv, Base64.NO_WRAP));
        envelope.put("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP));
        return envelope.toString();
    }

    static ParsedEnvelope parseEnvelope(String raw) throws JSONException {
        JSONObject envelope = new JSONObject(raw);
        if (!FORMAT.equals(envelope.optString("format"))) {
            throw new JSONException("Unsupported backup format");
        }
        if (envelope.optInt("version", -1) != VERSION) {
            throw new JSONException("Unsupported backup version");
        }
        boolean encrypted = envelope.optBoolean("encrypted", false);
        if (encrypted) {
            requireString(envelope, "salt");
            requireString(envelope, "iv");
            requireString(envelope, "ciphertext");
            return new ParsedEnvelope(true, null, raw);
        }
        JSONObject payload = envelope.optJSONObject("payload");
        if (payload == null) {
            throw new JSONException("Missing payload");
        }
        String payloadJson = payload.toString();
        validatePayload(payloadJson);
        return new ParsedEnvelope(false, payloadJson, raw);
    }

    static String decryptPayload(String rawEnvelope, String password) throws Exception {
        JSONObject envelope = new JSONObject(rawEnvelope);
        if (!FORMAT.equals(envelope.optString("format")) || envelope.optInt("version", -1) != VERSION) {
            throw new JSONException("Unsupported backup");
        }
        byte[] salt = Base64.decode(requireString(envelope, "salt"), Base64.NO_WRAP);
        byte[] iv = Base64.decode(requireString(envelope, "iv"), Base64.NO_WRAP);
        byte[] ciphertext = Base64.decode(requireString(envelope, "ciphertext"), Base64.NO_WRAP);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] plain = cipher.doFinal(ciphertext);
        String payload = new String(plain, StandardCharsets.UTF_8);
        validatePayload(payload);
        return payload;
    }

    private static void validatePayload(String payloadJson) throws JSONException {
        JSONObject payload = new JSONObject(payloadJson);
        if (!payload.has("entries") || !(payload.opt("entries") instanceof JSONArray)) {
            throw new JSONException("Payload has no entries array");
        }
    }

    private static String requireString(JSONObject object, String key) throws JSONException {
        String value = object.optString(key, "");
        if (value.isEmpty()) {
            throw new JSONException("Missing " + key);
        }
        return value;
    }

    private static byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }

    private static SecretKey deriveKey(String password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            SecretKey key = factory.generateSecret(spec);
            return new SecretKeySpec(key.getEncoded(), "AES");
        } finally {
            spec.clearPassword();
        }
    }
}
