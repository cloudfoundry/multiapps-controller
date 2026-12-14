package org.cloudfoundry.multiapps.controller.persistence.model;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import org.cloudfoundry.multiapps.common.Nullable;
import org.immutables.value.Value;

@Value.Immutable
@JsonSerialize(as = ImmutableLoggingConfiguration.class)
@JsonDeserialize(as = ImmutableLoggingConfiguration.class)
public interface LoggingConfiguration {

    String CREDENTIALS_SOURCE_SERVICE_KEY = "service-key";
    String CREDENTIALS_SOURCE_USER_PROVIDED_SERVICE = "user-provided-service";

    @Nullable
    String getId();

    @Nullable
    String getTargetOrg();

    @Nullable
    String getTargetSpace();

    @Nullable
    String getTargetSpaceGuid();

    @Nullable
    String getServiceInstanceGuid();

    @Nullable
    String getMtaOrg();

    @Nullable
    String getMtaSpace();

    @Nullable
    String getMtaSpaceId();

    @Nullable
    String getMtaId();

    @Nullable
    String getOperationId();

    @Nullable
    String getEndpointUrl();

    @Nullable
    String getServerCa();

    @Nullable
    String getClientCert();

    @Nullable
    String getClientKey();

    @Nullable
    LogLevel getLogLevel();

    @Value.Default
    default Boolean isFailSafe() {
        return false;
    }

    @Nullable
    String getServiceInstanceName();

    @Nullable
    String getServiceKeyName();

    @Nullable
    String getNamespace();

    @Value.Default
    default String getCredentialsSource() {
        return CREDENTIALS_SOURCE_SERVICE_KEY;
    }

    default boolean isCredentialsFromUserProvidedService() {
        return CREDENTIALS_SOURCE_USER_PROVIDED_SERVICE.equals(getCredentialsSource());
    }
}
