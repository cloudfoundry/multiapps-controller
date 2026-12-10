package org.cloudfoundry.multiapps.controller.process.util;

import java.text.MessageFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;
import org.cloudfoundry.multiapps.common.SLException;
import org.cloudfoundry.multiapps.common.util.MiscUtil;
import org.cloudfoundry.multiapps.controller.client.facade.CloudControllerClient;
import org.cloudfoundry.multiapps.controller.client.facade.CloudOperationException;
import org.cloudfoundry.multiapps.controller.client.facade.domain.CloudServiceInstance;
import org.cloudfoundry.multiapps.controller.client.facade.domain.CloudServiceKey;
import org.cloudfoundry.multiapps.controller.core.cf.CloudControllerClientFactory;
import org.cloudfoundry.multiapps.controller.core.model.SupportedParameters;
import org.cloudfoundry.multiapps.controller.core.security.token.TokenService;
import org.cloudfoundry.multiapps.controller.core.util.NameUtil;
import org.cloudfoundry.multiapps.controller.persistence.model.ImmutableLoggingConfiguration;
import org.cloudfoundry.multiapps.controller.persistence.model.LogLevel;
import org.cloudfoundry.multiapps.controller.persistence.model.LoggingConfiguration;
import org.cloudfoundry.multiapps.controller.process.Messages;
import org.cloudfoundry.multiapps.controller.process.steps.ProcessContext;
import org.cloudfoundry.multiapps.controller.process.variables.Variables;
import org.cloudfoundry.multiapps.mta.model.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.cloudfoundry.multiapps.controller.persistence.Messages.INVALID_LOG_LEVEL_0;

public class LoggingConfigurationBuilder {

    private static final String CREDENTIAL_KEY_INGEST_MTLS_ENDPOINT = "ingest-mtls-endpoint";
    private static final String CREDENTIAL_KEY_SERVER_CA = "server-ca";
    private static final String CREDENTIAL_KEY_INGEST_MTLS_CERT = "ingest-mtls-cert";
    private static final String CREDENTIAL_KEY_INGEST_MTLS_KEY = "ingest-mtls-key";
    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingConfigurationBuilder.class);

    private final CloudControllerClientFactory clientFactory;
    private final ProcessContext context;
    private final TokenService tokenService;

    public LoggingConfigurationBuilder(CloudControllerClientFactory clientFactory, ProcessContext context,
                                       TokenService tokenService) {
        this.clientFactory = clientFactory;
        this.context = context;
        this.tokenService = tokenService;
    }

    public LoggingConfiguration buildConfigurationFromResource(Resource resource) {
        try {
            LoggingConfiguration loggingConfiguration = isUserProvidedServiceSource(resource)
                ? getCredentialsFromUserProvidedService(resource)
                : getCredentialsFromServiceKey(resource);
            if (loggingConfiguration == null) {
                return null;
            }

            String correlationId = context.getVariable(Variables.CORRELATION_ID);
            String spaceName = getTargetSpace(resource, context.getVariable(Variables.SPACE_NAME));
            String orgName = getTargetOrg(resource, context.getVariable(Variables.ORGANIZATION_NAME));
            String targetSpaceGuid = resolveTargetSpaceGuid(orgName, spaceName);
            LogLevel logLevel = getLogLevelsFromConfiguration(resource);

            return ImmutableLoggingConfiguration.copyOf(loggingConfiguration)
                                                .withId(UUID.randomUUID()
                                                            .toString())
                                                .withOperationId(correlationId)
                                                .withTargetSpace(spaceName)
                                                .withTargetSpaceGuid(targetSpaceGuid)
                                                .withTargetOrg(orgName)
                                                .withMtaId(context.getVariable(Variables.MTA_ID))
                                                .withMtaSpaceId(context.getVariable(Variables.SPACE_GUID))
                                                .withMtaSpace(context.getVariable(Variables.SPACE_NAME))
                                                .withMtaOrg(context.getVariable(Variables.ORGANIZATION_NAME))
                                                .withNamespace(context.getVariable(Variables.MTA_NAMESPACE))
                                                .withLogLevel(logLevel)
                                                .withIsFailSafe(resource.isOptional());
        } catch (SLException | CloudOperationException e) {
            handleCloudLoggingException(e, resource.isOptional());
            return null;
        }
    }

    private boolean isUserProvidedServiceSource(Resource resource) {
        Object credentialsSource = resource.getParameters()
                                           .get(SupportedParameters.CREDENTIALS_SOURCE);
        return LoggingConfiguration.CREDENTIALS_SOURCE_USER_PROVIDED_SERVICE.equals(credentialsSource);
    }

    private LogLevel getLogLevelsFromConfiguration(Resource resource) {
        if (!resource.getParameters()
                     .containsKey(SupportedParameters.LOG_LEVEL)) {
            return LogLevel.INFO;
        }
        String logLevelFromDescriptor = MiscUtil.cast(resource.getParameters()
                                                              .get(SupportedParameters.LOG_LEVEL));
        if (LogLevel.isValid(logLevelFromDescriptor)) {
            return LogLevel.get(logLevelFromDescriptor);
        }
        if (!resource.isOptional()) {
            throw new SLException(MessageFormat.format(INVALID_LOG_LEVEL_0, logLevelFromDescriptor));
        }
        return LogLevel.INFO;
    }

    private boolean areCloudLoggingParametersInvalid(String serviceInstanceName, String serviceKeyName) {
        return StringUtils.isEmpty(serviceInstanceName) || StringUtils.isEmpty(serviceKeyName);
    }

    private String getServiceKeyName(Resource resource) {
        return MiscUtil.cast(resource.getParameters()
                                     .get(SupportedParameters.SERVICE_KEY_NAME));
    }

    public LoggingConfiguration getCredentialsFromServiceKey(LoggingConfiguration loggingConfiguration, ProcessContext context) {
        try {
            if (loggingConfiguration.isCredentialsFromUserProvidedService()) {
                return getCredentialsFromUserProvidedService(loggingConfiguration, context);
            }
            CloudServiceKey loggingServiceKey = getServiceKeyWithLoggingConfiguration(loggingConfiguration);
            if (loggingServiceKey == null) {
                return null;
            }
            Map<String, Object> credentials = loggingServiceKey.getCredentials();
            if (credentials == null) {
                return handleMissingCredentials(Messages.FAILED_TO_GET_CLOUD_LOGGING_SERVICE_KEY, loggingConfiguration.isFailSafe());
            }

            String endpoint = getCredential(CREDENTIAL_KEY_INGEST_MTLS_ENDPOINT, credentials);
            String serverCa = getCredential(CREDENTIAL_KEY_SERVER_CA, credentials);
            String ingestMtlsCert = getCredential(CREDENTIAL_KEY_INGEST_MTLS_CERT, credentials);
            String ingestMtlsKey = getCredential(CREDENTIAL_KEY_INGEST_MTLS_KEY, credentials);

            return ImmutableLoggingConfiguration.copyOf(loggingConfiguration)
                                                .withOperationId(context.getVariable(Variables.CORRELATION_ID))
                                                .withMtaSpaceId(context.getVariable(Variables.SPACE_GUID))
                                                .withServiceInstanceGuid(toGuidString(loggingServiceKey.getServiceInstance()
                                                                                                       .getGuid()))
                                                .withServerCa(serverCa)
                                                .withEndpointUrl(endpoint)
                                                .withClientCert(ingestMtlsCert)
                                                .withClientKey(ingestMtlsKey);
        } catch (SLException | CloudOperationException e) {
            handleCloudLoggingException(e, loggingConfiguration.isFailSafe());
            return null;
        }
    }

    private LoggingConfiguration getCredentialsFromUserProvidedService(LoggingConfiguration loggingConfiguration, ProcessContext context) {
        Map<String, Object> credentials = getUserProvidedServiceCredentials(loggingConfiguration.getServiceInstanceName(),
                                                                            loggingConfiguration.getTargetOrg(),
                                                                            loggingConfiguration.getTargetSpace(),
                                                                            loggingConfiguration.isFailSafe());
        if (credentials == null) {
            return null;
        }

        String endpoint = getCredential(CREDENTIAL_KEY_INGEST_MTLS_ENDPOINT, credentials);
        String serverCa = getCredential(CREDENTIAL_KEY_SERVER_CA, credentials);
        String ingestMtlsCert = getCredential(CREDENTIAL_KEY_INGEST_MTLS_CERT, credentials);
        String ingestMtlsKey = getCredential(CREDENTIAL_KEY_INGEST_MTLS_KEY, credentials);

        return ImmutableLoggingConfiguration.copyOf(loggingConfiguration)
                                            .withOperationId(context.getVariable(Variables.CORRELATION_ID))
                                            .withMtaSpaceId(context.getVariable(Variables.SPACE_GUID))
                                            .withServerCa(serverCa)
                                            .withEndpointUrl(endpoint)
                                            .withClientCert(ingestMtlsCert)
                                            .withClientKey(ingestMtlsKey);
    }

    private CloudServiceKey getServiceKeyWithResource(Resource resource) {
        return getCloudLoggingServiceKey(NameUtil.getServiceInstanceNameOrDefault(resource), getServiceKeyName(resource),
                                         getTargetOrg(resource, context.getVariable(Variables.ORGANIZATION_NAME)),
                                         getTargetSpace(resource, context.getVariable(Variables.SPACE_NAME)),
                                         resource.isOptional());
    }

    private CloudServiceKey getServiceKeyWithLoggingConfiguration(LoggingConfiguration loggingConfiguration) {
        return getCloudLoggingServiceKey(loggingConfiguration.getServiceInstanceName(), loggingConfiguration.getServiceKeyName(),
                                         loggingConfiguration.getTargetOrg(), loggingConfiguration.getTargetSpace(),
                                         loggingConfiguration.isFailSafe());
    }

    private CloudServiceKey getCloudLoggingServiceKey(String serviceInstanceName, String serviceKeyName, String destinationOrg,
                                                      String destinationSpace, boolean isFailSafe) {
        Optional<CloudServiceKey> cloudServiceKey = getCloudLoggingServiceKeyOptional(serviceInstanceName, serviceKeyName, destinationOrg,
                                                                                      destinationSpace);

        if (cloudServiceKey.isPresent()) {
            return cloudServiceKey.get();
        }
        if (isFailSafe) {
            warnOptionalSkipped(MessageFormat.format(Messages.CLOUD_LOGGING_SERVICE_KEY_NOT_FOUND_OPTIONAL, serviceKeyName,
                                                     serviceInstanceName));
            return null;
        }
        throw new SLException(Messages.FAILED_TO_GET_CLOUD_LOGGING_SERVICE_KEY);
    }

    private Optional<CloudServiceKey> getCloudLoggingServiceKeyOptional(String serviceInstanceName, String serviceKeyName,
                                                                        String destinationOrg, String destinationSpace) {
        if (areCloudLoggingParametersInvalid(serviceInstanceName, serviceKeyName)) {
            return Optional.empty();
        }
        CloudControllerClient client = createCloudControllerClient(destinationOrg, destinationSpace);
        try {
            CloudServiceKey loggingServiceKey = client.getServiceKey(serviceInstanceName, serviceKeyName);
            return Optional.ofNullable(loggingServiceKey);
        } catch (CloudOperationException e) {
            LOGGER.warn(Messages.CLOUD_LOGGING_SERVICE_KEY_NOT_ACCESSIBLE, e.getMessage(), e);
            context.getStepLogger()
                   .warnWithoutProgressMessage(e, Messages.CLOUD_LOGGING_SERVICE_KEY_NOT_ACCESSIBLE, e.getMessage());
            return Optional.empty();
        }
    }

    private LoggingConfiguration getCredentialsFromServiceKey(Resource resource) {
        CloudServiceKey loggingServiceKey = getServiceKeyWithResource(resource);
        if (loggingServiceKey == null) {
            return null;
        }
        String serviceInstanceName = NameUtil.getServiceInstanceNameOrDefault(resource);
        Map<String, Object> credentials = loggingServiceKey.getCredentials();
        if (credentials == null) {
            return handleMissingCredentials(Messages.FAILED_TO_GET_CLOUD_LOGGING_SERVICE_KEY, resource.isOptional());
        }
        return getLoggingConfiguration(serviceInstanceName, loggingServiceKey.getServiceInstance()
                                                                             .getGuid(), loggingServiceKey.getName(), credentials);
    }

    private LoggingConfiguration getLoggingConfiguration(String serviceInstanceName, UUID serviceInstanceGuid, String serviceKeyName,
                                                         Map<String, Object> credentials) {
        String endpoint = getCredential(CREDENTIAL_KEY_INGEST_MTLS_ENDPOINT, credentials);
        String serverCa = getCredential(CREDENTIAL_KEY_SERVER_CA, credentials);
        String ingestMtlsCert = getCredential(CREDENTIAL_KEY_INGEST_MTLS_CERT, credentials);
        String ingestMtlsKey = getCredential(CREDENTIAL_KEY_INGEST_MTLS_KEY, credentials);

        return ImmutableLoggingConfiguration.builder()
                                            .serverCa(serverCa)
                                            .endpointUrl(endpoint)
                                            .clientKey(ingestMtlsKey)
                                            .clientCert(ingestMtlsCert)
                                            .serviceInstanceName(serviceInstanceName)
                                            .serviceInstanceGuid(toGuidString(serviceInstanceGuid))
                                            .serviceKeyName(serviceKeyName)
                                            .credentialsSource(serviceKeyName == null
                                                                   ? LoggingConfiguration.CREDENTIALS_SOURCE_USER_PROVIDED_SERVICE
                                                                   : LoggingConfiguration.CREDENTIALS_SOURCE_SERVICE_KEY)
                                            .build();
    }

    private String getCredential(String credentialsName, Map<String, Object> credentials) {
        String credential = (String) credentials.get(credentialsName);

        if (credential == null) {
            throw new SLException(MessageFormat.format(Messages.MISSING_REQUIRED_0_CREDENTIAL_FROM_SCL_EXPORT, credentialsName));
        }

        return credential;
    }

    private LoggingConfiguration getCredentialsFromUserProvidedService(Resource resource) {
        String serviceInstanceName = NameUtil.getServiceInstanceNameOrDefault(resource);
        Map<String, Object> credentials = getUserProvidedServiceCredentials(serviceInstanceName,
                                                                            getTargetOrg(resource,
                                                                                         context.getVariable(Variables.ORGANIZATION_NAME)),
                                                                            getTargetSpace(resource,
                                                                                           context.getVariable(Variables.SPACE_NAME)),
                                                                            resource.isOptional());
        if (credentials == null) {
            return null;
        }
        return getLoggingConfiguration(serviceInstanceName, null, null, credentials);
    }

    private Map<String, Object> getUserProvidedServiceCredentials(String serviceInstanceName, String destinationOrg,
                                                                  String destinationSpace, boolean isFailSafe) {
        if (StringUtils.isEmpty(serviceInstanceName)) {
            return handleMissingUserProvidedService(serviceInstanceName, isFailSafe);
        }
        CloudControllerClient client = createCloudControllerClient(destinationOrg, destinationSpace);
        CloudServiceInstance serviceInstance = getUserProvidedServiceInstance(serviceInstanceName, client);
        if (serviceInstance == null) {
            return handleMissingUserProvidedService(serviceInstanceName, isFailSafe);
        }
        Map<String, Object> credentials = client.getUserProvidedServiceInstanceParameters(serviceInstance.getGuid());
        if (credentials == null || credentials.isEmpty()) {
            return handleMissingUserProvidedService(serviceInstanceName, isFailSafe);
        }
        return credentials;
    }

    private CloudServiceInstance getUserProvidedServiceInstance(String serviceInstanceName, CloudControllerClient client) {
        try {
            return client.getServiceInstance(serviceInstanceName, false);
        } catch (CloudOperationException e) {
            LOGGER.warn(Messages.CLOUD_LOGGING_USER_PROVIDED_SERVICE_NOT_ACCESSIBLE, e.getMessage(), e);
            context.getStepLogger()
                   .warnWithoutProgressMessage(e, Messages.CLOUD_LOGGING_USER_PROVIDED_SERVICE_NOT_ACCESSIBLE, e.getMessage());
            return null;
        }
    }

    private LoggingConfiguration handleMissingCredentials(String message, boolean isFailSafe) {
        if (isFailSafe) {
            warnOptionalSkipped(message);
            return null;
        }
        throw new SLException(message);
    }

    private void handleCloudLoggingException(Exception e, boolean isFailSafe) {
        if (isFailSafe) {
            warnOptionalSkipped(MessageFormat.format(Messages.CLOUD_LOGGING_EXPORT_SKIPPED_OPTIONAL, e.getMessage()));
            return;
        }
        if (e instanceof SLException slException) {
            throw slException;
        }
        throw new SLException(e.getMessage(), e);
    }

    private void warnOptionalSkipped(String message) {
        LOGGER.warn(message);
        context.getStepLogger()
               .warn(message);
    }

    private Map<String, Object> handleMissingUserProvidedService(String serviceInstanceName, boolean isFailSafe) {
        if (isFailSafe) {
            warnOptionalSkipped(MessageFormat.format(Messages.CLOUD_LOGGING_USER_PROVIDED_SERVICE_NOT_FOUND_OPTIONAL, serviceInstanceName));
            return null;
        }
        throw new SLException(MessageFormat.format(Messages.FAILED_TO_GET_CLOUD_LOGGING_USER_PROVIDED_SERVICE, serviceInstanceName));
    }

    private CloudControllerClient createCloudControllerClient(String destinationOrg, String destinationSpace) {
        String currentTargetOrg = context.getVariable(Variables.ORGANIZATION_NAME);
        String currentTargetSpace = context.getVariable(Variables.SPACE_NAME);

        String targetOrg = getTargetOrg(destinationOrg, currentTargetOrg);
        String targetSpace = getTargetSpace(destinationSpace, currentTargetSpace);

        if (targetOrg.equals(currentTargetOrg) && targetSpace.equals(currentTargetSpace)) {
            return context.getControllerClient();
        }
        return clientFactory.createClient(tokenService.getToken(context.getVariable(Variables.USER_GUID)), targetOrg, targetSpace,
                                          context.getVariable(Variables.CORRELATION_ID));
    }

    private String resolveTargetSpaceGuid(String destinationOrg, String destinationSpace) {
        CloudControllerClient client = createCloudControllerClient(destinationOrg, destinationSpace);
        return toGuidString(client.getTarget()
                                  .getGuid());
    }

    private static String toGuidString(UUID guid) {
        return guid == null ? null : guid.toString();
    }

    private String getTargetOrg(String existingLoggingConfigurationOrg, String org) {
        return existingLoggingConfigurationOrg == null ? org : existingLoggingConfigurationOrg;
    }

    private String getTargetSpace(String existingLoggingConfigurationSpace, String space) {
        return existingLoggingConfigurationSpace == null ? space : existingLoggingConfigurationSpace;
    }

    private String getTargetOrg(Resource resource, String org) {
        Map<String, Object> destination = getDestination(resource);
        if (destination == null) {
            return org;
        }
        return getDestination(resource).get(SupportedParameters.CLS_ORG_NAME) == null
            ? org
            : getDestination(resource).get(SupportedParameters.CLS_ORG_NAME)
                                      .toString();
    }

    private String getTargetSpace(Resource resource, String space) {
        Map<String, Object> destination = getDestination(resource);
        if (destination == null) {
            return space;
        }
        return destination.get(SupportedParameters.CLS_SPACE_NAME) == null
            ? space
            : destination.get(SupportedParameters.CLS_SPACE_NAME)
                         .toString();
    }

    private Map<String, Object> getDestination(Resource resource) {
        return MiscUtil.cast(resource.getParameters()
                                     .get(SupportedParameters.DESTINATION));
    }
}
