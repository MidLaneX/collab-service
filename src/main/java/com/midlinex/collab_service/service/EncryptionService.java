package com.midlinex.collab_service.service;

import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.Security;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class EncryptionService {

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 16;

    static {
        Security.addProvider(new BouncyCastleProvider());
    }

    /**
     * Generate a new AES-256 encryption key
     */
    public SecretKey generateKey() throws NoSuchAlgorithmException {
        KeyGenerator keyGenerator = KeyGenerator.getInstance(ALGORITHM);
        keyGenerator.init(256);
        return keyGenerator.generateKey();
    }

    /**
     * Convert SecretKey to Base64 string for storage
     */
    public String keyToString(SecretKey key) {
        return Base64.getEncoder().encodeToString(key.getEncoded());
    }

    /**
     * Convert Base64 string back to SecretKey
     */
    public SecretKey stringToKey(String keyString) {
        try {
            if (keyString == null || keyString.trim().isEmpty()) {
                throw new IllegalArgumentException("Key string cannot be null or empty");
            }
            
            // Validate that the string contains only valid Base64 characters
            if (!keyString.matches("^[A-Za-z0-9+/]*={0,2}$")) {
                log.error("Invalid Base64 characters detected in key string. String: {}", keyString);
                throw new IllegalArgumentException("Key string contains invalid Base64 characters");
            }
            
            byte[] keyBytes = Base64.getDecoder().decode(keyString);
            
            // Validate key length for AES-256 (should be 32 bytes)
            if (keyBytes.length != 32) {
                log.warn("Unexpected key length: {} bytes (expected 32 for AES-256)", keyBytes.length);
            }
            
            return new SecretKeySpec(keyBytes, ALGORITHM);
        } catch (IllegalArgumentException e) {
            log.error("Failed to decode Base64 key string: {}", e.getMessage());
            log.debug("Problematic key string: {}", keyString);
            throw new RuntimeException("Invalid encryption key format", e);
        } catch (Exception e) {
            log.error("Unexpected error converting key string to SecretKey: {}", e.getMessage());
            throw new RuntimeException("Failed to convert key string to SecretKey", e);
        }
    }

    /**
     * Encrypt text using AES-GCM
     */
    public String encrypt(String plaintext, SecretKey key) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            
            // Generate random IV
            byte[] iv = new byte[GCM_IV_LENGTH];
            new SecureRandom().nextBytes(iv);
            
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, gcmParameterSpec);
            
            byte[] encryptedData = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            
            // Combine IV and encrypted data
            byte[] encryptedWithIv = new byte[GCM_IV_LENGTH + encryptedData.length];
            System.arraycopy(iv, 0, encryptedWithIv, 0, GCM_IV_LENGTH);
            System.arraycopy(encryptedData, 0, encryptedWithIv, GCM_IV_LENGTH, encryptedData.length);
            
            return Base64.getEncoder().encodeToString(encryptedWithIv);
        } catch (Exception e) {
            log.error("Error encrypting data", e);
            throw new RuntimeException("Encryption failed", e);
        }
    }

    /**
     * Decrypt text using AES-GCM
     */
    public String decrypt(String encryptedText, SecretKey key) {
        if (encryptedText == null || encryptedText.trim().isEmpty()) {
            log.warn("Attempted to decrypt null or empty string");
            throw new RuntimeException("Cannot decrypt null or empty string");
        }
        
        try {
            // Validate Base64 format before attempting to decode
            if (!isValidBase64(encryptedText)) {
                log.error("Invalid Base64 format detected in encrypted text: {}", 
                         encryptedText.length() > 50 ? encryptedText.substring(0, 50) + "..." : encryptedText);
                throw new RuntimeException("Encrypted text is not valid Base64 format");
            }
            
            byte[] encryptedWithIv = Base64.getDecoder().decode(encryptedText);
            
            // Validate minimum length for IV + encrypted data
            if (encryptedWithIv.length < GCM_IV_LENGTH + 1) {
                log.error("Encrypted data too short. Expected at least {} bytes, got {}", 
                         GCM_IV_LENGTH + 1, encryptedWithIv.length);
                throw new RuntimeException("Encrypted data is too short");
            }
            
            // Extract IV and encrypted data
            byte[] iv = new byte[GCM_IV_LENGTH];
            byte[] encryptedData = new byte[encryptedWithIv.length - GCM_IV_LENGTH];
            
            System.arraycopy(encryptedWithIv, 0, iv, 0, GCM_IV_LENGTH);
            System.arraycopy(encryptedWithIv, GCM_IV_LENGTH, encryptedData, 0, encryptedData.length);
            
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, gcmParameterSpec);
            
            byte[] decryptedData = cipher.doFinal(encryptedData);
            return new String(decryptedData, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            log.error("Base64 decoding failed for encrypted text: {}", e.getMessage());
            throw new RuntimeException("Invalid Base64 format in encrypted data", e);
        } catch (Exception e) {
            log.error("Error decrypting data", e);
            throw new RuntimeException("Decryption failed", e);
        }
    }
    
    /**
     * Validate if a string is valid Base64
     */
    private boolean isValidBase64(String str) {
        try {
            // Check for valid Base64 characters
            if (!str.matches("^[A-Za-z0-9+/]*={0,2}$")) {
                return false;
            }
            
            // Try to decode - this will throw if invalid
            Base64.getDecoder().decode(str);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Encrypt file content
     */
    public byte[] encryptFile(byte[] fileContent, SecretKey key) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            
            // Generate random IV
            byte[] iv = new byte[GCM_IV_LENGTH];
            new SecureRandom().nextBytes(iv);
            
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, gcmParameterSpec);
            
            byte[] encryptedData = cipher.doFinal(fileContent);
            
            // Combine IV and encrypted data
            byte[] encryptedWithIv = new byte[GCM_IV_LENGTH + encryptedData.length];
            System.arraycopy(iv, 0, encryptedWithIv, 0, GCM_IV_LENGTH);
            System.arraycopy(encryptedData, 0, encryptedWithIv, GCM_IV_LENGTH, encryptedData.length);
            
            return encryptedWithIv;
        } catch (Exception e) {
            log.error("Error encrypting file", e);
            throw new RuntimeException("File encryption failed", e);
        }
    }

    /**
     * Decrypt file content
     */
    public byte[] decryptFile(byte[] encryptedContent, SecretKey key) {
        try {
            // Extract IV and encrypted data
            byte[] iv = new byte[GCM_IV_LENGTH];
            byte[] encryptedData = new byte[encryptedContent.length - GCM_IV_LENGTH];
            
            System.arraycopy(encryptedContent, 0, iv, 0, GCM_IV_LENGTH);
            System.arraycopy(encryptedContent, GCM_IV_LENGTH, encryptedData, 0, encryptedData.length);
            
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, gcmParameterSpec);
            
            return cipher.doFinal(encryptedData);
        } catch (Exception e) {
            log.error("Error decrypting file", e);
            throw new RuntimeException("File decryption failed", e);
        }
    }
}
