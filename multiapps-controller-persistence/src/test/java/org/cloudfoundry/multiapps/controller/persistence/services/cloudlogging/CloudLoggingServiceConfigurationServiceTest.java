package org.cloudfoundry.multiapps.controller.persistence.services.cloudlogging;

import java.util.List;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.cloudfoundry.multiapps.controller.persistence.dto.LoggingConfigurationDto;
import org.cloudfoundry.multiapps.controller.persistence.model.ImmutableLoggingConfiguration;
import org.cloudfoundry.multiapps.controller.persistence.model.LogLevel;
import org.cloudfoundry.multiapps.controller.persistence.model.LoggingConfiguration;
import org.cloudfoundry.multiapps.controller.persistence.services.cloudlogging.CloudLoggingServiceConfigurationService.LoggingConfigurationMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudLoggingServiceConfigurationServiceTest {

    private static final String SPACE_ID_1 = "space-id-1";
    private static final String SPACE_ID_2 = "space-id-2";
    private static final String MTA_SPACE_1 = "mta-space-1";
    private static final String MTA_ID_1 = "mta-id-1";
    private static final String MTA_ID_2 = "mta-id-2";
    private static final String ID_1 = "id-1";
    private static final String ID_2 = "id-2";

    private EntityManagerFactory entityManagerFactory;
    private CloudLoggingServiceConfigurationService service;
    private final LoggingConfigurationMapper mapper = new LoggingConfigurationMapper();

    @BeforeEach
    void setUp() {
        entityManagerFactory = Persistence.createEntityManagerFactory("TestDefault");
        service = new CloudLoggingServiceConfigurationService(entityManagerFactory);
    }

    @AfterEach
    void tearDown() {
        service.createQuery()
               .mtaSpaceId(SPACE_ID_1)
               .list()
               .forEach(config -> service.createQuery()
                                         .id(config.getId())
                                         .delete());
        service.createQuery()
               .mtaSpaceId(SPACE_ID_2)
               .list()
               .forEach(config -> service.createQuery()
                                         .id(config.getId())
                                         .delete());
        entityManagerFactory.close();
    }

    @Test
    void testStoreAndGetConfiguration() {
        LoggingConfiguration config = buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns-1");
        service.add(config);

        LoggingConfiguration result = getConfiguration(MTA_SPACE_1, MTA_ID_1, "ns-1");

        assertNotNull(result);
        assertEquals(ID_1, result.getId());
        assertEquals(MTA_ID_1, result.getMtaId());
        assertEquals(MTA_SPACE_1, result.getMtaSpace());
        assertEquals(SPACE_ID_1, result.getMtaSpaceId());
        assertEquals(LogLevel.INFO, result.getLogLevel());
    }

    @Test
    void testGetConfigurationWithNullNamespace() {
        LoggingConfiguration config = buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, null);
        service.add(config);

        LoggingConfiguration result = getConfiguration(MTA_SPACE_1, MTA_ID_1, null);

        assertNotNull(result);
        assertEquals(ID_1, result.getId());
    }

    @Test
    void testGetConfigurationReturnsNullWhenNotFound() {
        LoggingConfiguration result = getConfiguration("nonexistent-space", "nonexistent-mta", "ns");

        assertNull(result);
    }

    @Test
    void testDeleteConfiguration() {
        LoggingConfiguration config = buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns-2");
        service.add(config);

        service.createQuery()
               .id(ID_1)
               .delete();

        assertNull(getConfiguration(MTA_SPACE_1, MTA_ID_1, "ns-2"));
    }

    @Test
    void testDeleteConfigurationNonExistentIdDoesNotThrow() {
        int deletedCount = service.createQuery()
                                  .id("nonexistent-id")
                                  .delete();

        assertEquals(0, deletedCount);
    }

    @Test
    void testUpdateConfiguration() {
        LoggingConfiguration config = buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns-3");
        service.add(config);

        LoggingConfiguration updated = ImmutableLoggingConfiguration.builder()
                                                                    .from(config)
                                                                    .logLevel(LogLevel.ERROR)
                                                                    .serviceInstanceName("updated-instance")
                                                                    .build();
        service.update(config, updated);

        LoggingConfiguration result = getConfiguration(MTA_SPACE_1, MTA_ID_1, "ns-3");
        assertNotNull(result);
        assertEquals(LogLevel.ERROR, result.getLogLevel());
        assertEquals("updated-instance", result.getServiceInstanceName());
    }

    @Test
    void testUpdateConfigurationWithNullNamespace() {
        LoggingConfiguration config = buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, null);
        service.add(config);

        LoggingConfiguration updated = ImmutableLoggingConfiguration.builder()
                                                                    .from(config)
                                                                    .logLevel(LogLevel.WARN)
                                                                    .build();
        service.update(config, updated);

        LoggingConfiguration result = getConfiguration(MTA_SPACE_1, MTA_ID_1, null);
        assertNotNull(result);
        assertEquals(LogLevel.WARN, result.getLogLevel());
    }

    @Test
    void testGetAllConfigurationsFromSpaceReturnsAllForSpace() {
        service.add(buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns-4"));
        service.add(buildConfiguration(ID_2, SPACE_ID_1, MTA_SPACE_1, MTA_ID_2, "ns-5"));

        List<LoggingConfiguration> results = service.createQuery()
                                                    .mtaSpaceId(SPACE_ID_1)
                                                    .list();

        assertEquals(2, results.size());
    }

    @Test
    void testGetAllConfigurationsFromSpaceReturnsEmptyListWhenNoneExist() {
        List<LoggingConfiguration> results = service.createQuery()
                                                    .mtaSpaceId("unknown-space")
                                                    .list();

        assertEquals(0, results.size());
    }

    @Test
    void testGetAllConfigurationsFromSpaceDoesNotReturnConfigurationsFromOtherSpaces() {
        service.add(buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns-6"));
        service.add(buildConfiguration(ID_2, SPACE_ID_2, "mta-space-2", MTA_ID_2, "ns-7"));

        List<LoggingConfiguration> results = service.createQuery()
                                                    .mtaSpaceId(SPACE_ID_1)
                                                    .list();

        assertEquals(1, results.size());
        assertEquals(ID_1, results.get(0)
                                  .getId());
    }

    // --- LoggingConfigurationMapper credentials-source round-trip (no persistence needed) ---

    @Test
    void testMapperToDtoCopiesCredentialsSource() {
        LoggingConfiguration config = ImmutableLoggingConfiguration.builder()
                                                                   .from(buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns"))
                                                                   .credentialsSource(
                                                                       LoggingConfiguration.CREDENTIALS_SOURCE_USER_PROVIDED_SERVICE)
                                                                   .serviceKeyName(null)
                                                                   .build();

        LoggingConfigurationDto dto = mapper.toDto(config);

        assertEquals(LoggingConfiguration.CREDENTIALS_SOURCE_USER_PROVIDED_SERVICE, dto.getCredentialsSource());
        assertNull(dto.getServiceKeyName());
    }

    @Test
    void testMapperRoundTripPreservesUserProvidedServiceSourceWithNullServiceKeyName() {
        LoggingConfiguration config = ImmutableLoggingConfiguration.builder()
                                                                   .from(buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns"))
                                                                   .credentialsSource(
                                                                       LoggingConfiguration.CREDENTIALS_SOURCE_USER_PROVIDED_SERVICE)
                                                                   .serviceKeyName(null)
                                                                   .build();

        LoggingConfiguration result = mapper.fromDto(mapper.toDto(config));

        assertEquals(LoggingConfiguration.CREDENTIALS_SOURCE_USER_PROVIDED_SERVICE, result.getCredentialsSource());
        assertTrue(result.isCredentialsFromUserProvidedService());
        assertNull(result.getServiceKeyName());
    }

    @Test
    void testMapperRoundTripPreservesServiceKeySource() {
        LoggingConfiguration config = buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns");

        LoggingConfiguration result = mapper.fromDto(mapper.toDto(config));

        assertEquals(LoggingConfiguration.CREDENTIALS_SOURCE_SERVICE_KEY, result.getCredentialsSource());
        assertFalse(result.isCredentialsFromUserProvidedService());
        assertEquals("my-cls-key", result.getServiceKeyName());
    }

    @Test
    void testMapperFromDtoFallsBackToDefaultSourceWhenNull() {
        LoggingConfigurationDto dto = mapper.toDto(buildConfiguration(ID_1, SPACE_ID_1, MTA_SPACE_1, MTA_ID_1, "ns"));
        dto.setCredentialsSource(null);

        LoggingConfiguration result = mapper.fromDto(dto);

        assertEquals(LoggingConfiguration.CREDENTIALS_SOURCE_SERVICE_KEY, result.getCredentialsSource());
    }

    private LoggingConfiguration getConfiguration(String mtaSpace, String mtaId, String namespace) {
        return service.createQuery()
                      .mtaSpace(mtaSpace)
                      .mtaId(mtaId)
                      .namespace(namespace)
                      .list()
                      .stream()
                      .findFirst()
                      .orElse(null);
    }

    private LoggingConfiguration buildConfiguration(String id, String mtaSpaceId, String mtaSpace, String mtaId, String namespace) {
        return ImmutableLoggingConfiguration.builder()
                                            .id(id)
                                            .mtaSpaceId(mtaSpaceId)
                                            .mtaSpace(mtaSpace)
                                            .mtaId(mtaId)
                                            .mtaOrg("mta-org")
                                            .targetSpace("target-space")
                                            .targetOrg("target-org")
                                            .serviceInstanceName("my-cls-instance")
                                            .serviceKeyName("my-cls-key")
                                            .logLevel(LogLevel.INFO)
                                            .isFailSafe(true)
                                            .namespace(namespace)
                                            .build();
    }
}
