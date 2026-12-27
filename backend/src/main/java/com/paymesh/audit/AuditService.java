package com.paymesh.audit;

import com.paymesh.common.PageResponse;
import com.paymesh.security.CurrentUserProvider;
import com.paymesh.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditService {

    public record AuditLogDto(
            UUID id,
            String actor,
            String actorRole,
            String action,
            String entityType,
            String entityId,
            String description,
            String severity,
            Instant createdAt
    ) {
        public static AuditLogDto from(AuditLog a) {
            return new AuditLogDto(
                    a.getId(), a.getActor(), a.getActorRole(), a.getAction(),
                    a.getEntityType(), a.getEntityId(), a.getDescription(),
                    a.getSeverity(), a.getCreatedAt()
            );
        }
    }

    private final AuditLogRepository repository;
    private final CurrentUserProvider currentUserProvider;

    public AuditService(AuditLogRepository repository, CurrentUserProvider currentUserProvider) {
        this.repository = repository;
        this.currentUserProvider = currentUserProvider;
    }

    @Transactional
    public AuditLog record(String action, String entityType, String entityId, String description, String severity) {
        User current = currentUserProvider.getCurrentUser().orElse(null);
        return recordWithActor(
                current != null ? current.getEmail() : "SYSTEM",
                current != null ? current.getRole().name() : "SYSTEM",
                action, entityType, entityId, description, severity
        );
    }

    @Transactional
    public AuditLog recordWithActor(String actor, String actorRole, String action, String entityType, String entityId, String description, String severity) {
        AuditLog log = new AuditLog();
        log.setActor(actor);
        log.setActorRole(actorRole);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDescription(description);
        log.setSeverity(severity != null ? severity : "INFO");
        return repository.save(log);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogDto> list(String action, String entityType, String search, int page, int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        String normAction = (action == null || action.isBlank()) ? null : action.trim();
        String normEntity = (entityType == null || entityType.isBlank()) ? null : entityType.trim();
        String normSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<AuditLogDto> result = repository.search(normAction, normEntity, normSearch, pageable).map(AuditLogDto::from);
        return PageResponse.from(result);
    }
}
