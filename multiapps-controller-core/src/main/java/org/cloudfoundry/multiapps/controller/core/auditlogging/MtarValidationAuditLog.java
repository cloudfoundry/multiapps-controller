package org.cloudfoundry.multiapps.controller.core.auditlogging;

import java.text.MessageFormat;
import java.util.HashMap;
import java.util.Map;

import org.cloudfoundry.multiapps.controller.core.Messages;
import org.cloudfoundry.multiapps.controller.core.auditlogging.model.AuditLogConfiguration;

public class MtarValidationAuditLog {

    private static final String FILE_ID_PROPERTY_NAME = "fileId";
    private static final String DETECTED_TYPE_PROPERTY_NAME = "detectedType";

    private final AuditLoggingFacade auditLoggingFacade;

    public MtarValidationAuditLog(AuditLoggingFacade auditLoggingFacade) {
        this.auditLoggingFacade = auditLoggingFacade;
    }

    public void logArchiveFileTypeAccepted(String username, String spaceGuid, String fileId, String detectedType) {
        String performedAction = MessageFormat.format(Messages.VALIDATE_ARCHIVE_FILE_TYPE_AUDIT_LOG_MESSAGE, spaceGuid);
        auditLoggingFacade.logDataAccessAuditLog(new AuditLogConfiguration(username,
                                                                           spaceGuid,
                                                                           performedAction,
                                                                           Messages.ARCHIVE_FILE_TYPE_VALIDATION_AUDIT_LOG_CONFIG,
                                                                           buildIdentifiers(fileId, detectedType)));
    }

    public void logArchiveFileTypeRejected(String username, String spaceGuid, String fileId, String detectedType) {
        String performedAction = MessageFormat.format(Messages.VALIDATE_ARCHIVE_FILE_TYPE_AUDIT_LOG_MESSAGE, spaceGuid);
        auditLoggingFacade.logSecurityIncident(new AuditLogConfiguration(username,
                                                                         spaceGuid,
                                                                         performedAction,
                                                                         Messages.ARCHIVE_FILE_TYPE_VALIDATION_AUDIT_LOG_CONFIG,
                                                                         buildIdentifiers(fileId, detectedType)));
    }

    private Map<String, String> buildIdentifiers(String fileId, String detectedType) {
        Map<String, String> identifiers = new HashMap<>();
        identifiers.put(FILE_ID_PROPERTY_NAME, fileId);
        identifiers.put(DETECTED_TYPE_PROPERTY_NAME, detectedType);
        return identifiers;
    }

}
