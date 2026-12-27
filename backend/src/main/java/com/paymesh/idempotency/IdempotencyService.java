package com.paymesh.idempotency;

import com.paymesh.common.PayMeshException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;

    public IdempotencyService(IdempotencyRecordRepository repository) {
        this.repository = repository;
    }

    public String computeHash(String canonicalPayload) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(canonicalPayload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    @Transactional(readOnly = true)
    public Optional<IdempotencyRecord> checkExisting(String key, String requestHash) {
        Optional<IdempotencyRecord> existing = repository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            if (!record.getRequestHash().equals(requestHash)) {
                throw PayMeshException.conflict(
                        "IDEMPOTENCY_KEY_CONFLICT",
                        "Idempotency key '" + key + "' was already used with a different request payload."
                );
            }
            if (record.getStatus() == IdempotencyRecord.Status.IN_PROGRESS) {
                throw PayMeshException.conflict(
                        "REQUEST_IN_PROGRESS",
                        "A request with idempotency key '" + key + "' is currently being processed."
                );
            }
        }
        return existing;
    }

    @Transactional
    public IdempotencyRecord start(String key, String requestHash, String resourceType) {
        IdempotencyRecord record = new IdempotencyRecord();
        record.setIdempotencyKey(key);
        record.setRequestHash(requestHash);
        record.setResourceType(resourceType);
        record.setStatus(IdempotencyRecord.Status.IN_PROGRESS);
        return repository.saveAndFlush(record);
    }

    @Transactional
    public void complete(IdempotencyRecord record, UUID resourceId, int responseStatus, String responseBody) {
        record.setResourceId(resourceId);
        record.setStatus(IdempotencyRecord.Status.COMPLETED);
        record.setResponseStatus(responseStatus);
        record.setResponseBody(responseBody);
        repository.save(record);
    }

    @Transactional
    public void markFailed(IdempotencyRecord record, int responseStatus, String responseBody) {
        record.setStatus(IdempotencyRecord.Status.FAILED);
        record.setResponseStatus(responseStatus);
        record.setResponseBody(responseBody);
        repository.save(record);
    }
}
