package com.saas.crm.dto.backup;

import java.time.OffsetDateTime;

public record BackupDetails(
    String name,
    long sizeBytes,
    OffsetDateTime lastModified,
    String contentType
) {}