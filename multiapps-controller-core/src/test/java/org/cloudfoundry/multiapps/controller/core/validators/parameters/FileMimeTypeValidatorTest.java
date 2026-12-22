package org.cloudfoundry.multiapps.controller.core.validators.parameters;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.cloudfoundry.multiapps.controller.core.Messages;
import org.cloudfoundry.multiapps.controller.core.helpers.DescriptorParserFacadeFactory;
import org.cloudfoundry.multiapps.controller.core.util.ApplicationConfiguration;
import org.cloudfoundry.multiapps.controller.core.validators.parameters.exception.UnsupportedFileTypeException;
import org.cloudfoundry.multiapps.controller.persistence.services.FileService;
import org.cloudfoundry.multiapps.controller.persistence.services.FileStorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class FileMimeTypeValidatorTest {

    @Mock
    private FileService fileService;

    private FileMimeTypeValidator fileMimeTypeValidator;

    private final String TEST_SPACE_ID = UUID.randomUUID()
                                             .toString();
    private final String TEST_FILE_ID = UUID.randomUUID()
                                            .toString();

    private DescriptorParserFacadeFactory descriptorParserFacadeFactory;

    @BeforeEach
    void setUp() throws Exception {
        MockitoAnnotations.openMocks(this)
                          .close();
        int maxAliases = 5;
        ApplicationConfiguration applicationConfiguration = Mockito.mock(ApplicationConfiguration.class);
        when(applicationConfiguration.getSnakeyamlMaxAliasesForCollections())
            .thenReturn(maxAliases);
        descriptorParserFacadeFactory = new DescriptorParserFacadeFactory(applicationConfiguration);
        fileMimeTypeValidator = new FileMimeTypeValidator(fileService, descriptorParserFacadeFactory);
    }

    @Test
    void testValidationWithCorrectYaml() throws FileStorageException {
        InputStream mtadYaml = getClass().getResourceAsStream("valid-format.yaml");
        when(fileService.openInputStream(TEST_SPACE_ID, TEST_FILE_ID)).thenReturn(mtadYaml);
        fileMimeTypeValidator = new FileMimeTypeValidator(fileService, descriptorParserFacadeFactory);
        fileMimeTypeValidator.validateFileType(TEST_SPACE_ID, TEST_FILE_ID, message -> {
        });
    }

    @Test
    void testValidationWithDuplicateKeys() throws FileStorageException {
        InputStream mtadYaml = getClass().getResourceAsStream("duplicate-key.yaml");
        when(fileService.openInputStream(TEST_SPACE_ID, TEST_FILE_ID)).thenReturn(mtadYaml);
        fileMimeTypeValidator = new FileMimeTypeValidator(fileService, descriptorParserFacadeFactory);
        fileMimeTypeValidator.validateFileType(TEST_SPACE_ID, TEST_FILE_ID, message -> {
            boolean doesMessageContainWarningMessage = message.contains(Messages.EXTENSION_DESCRIPTORS_COULD_NOT_BE_PARSED_TO_VALID_YAML);
            boolean doesMessageContainException = message.contains("Error while parsing YAML string");
            assertTrue(doesMessageContainException || doesMessageContainWarningMessage);
        });
    }

    @Test
    void testValidateArchiveFileTypeAcceptsZip() throws Exception {
        InputStream zipStream = buildZipInputStream();
        when(fileService.openInputStream(TEST_SPACE_ID, TEST_FILE_ID)).thenReturn(zipStream);
        String detectedType = fileMimeTypeValidator.validateArchiveFileType(TEST_SPACE_ID, TEST_FILE_ID);
        assertEquals("application/zip", detectedType);
    }

    @Test
    void testValidateArchiveFileTypeRejectsNonArchive() throws FileStorageException {
        InputStream mtadYaml = getClass().getResourceAsStream("valid-format.yaml");
        when(fileService.openInputStream(TEST_SPACE_ID, TEST_FILE_ID)).thenReturn(mtadYaml);
        UnsupportedFileTypeException exception = assertThrows(UnsupportedFileTypeException.class,
                                                             () -> fileMimeTypeValidator.validateArchiveFileType(TEST_SPACE_ID,
                                                                                                                 TEST_FILE_ID));
        assertEquals("text/plain", exception.getDetectedType());
    }

    @Test
    void testValidateUploadFileTypeAcceptsZip() throws Exception {
        try (InputStream zipStream = buildZipInputStream()) {
            String detectedType = fileMimeTypeValidator.validateUploadFileType(zipStream);
            assertEquals("application/zip", detectedType);
        }
    }

    @Test
    void testValidateUploadFileTypeAcceptsTextPlain() throws Exception {
        try (InputStream mtadYaml = getClass().getResourceAsStream("valid-format.yaml")) {
            String detectedType = fileMimeTypeValidator.validateUploadFileType(mtadYaml);
            assertEquals("text/plain", detectedType);
        }
    }

    @Test
    void testValidateUploadFileTypeRejectsUnsupportedType() {
        InputStream pngStream = new ByteArrayInputStream(new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A });
        UnsupportedFileTypeException exception = assertThrows(UnsupportedFileTypeException.class,
                                                             () -> fileMimeTypeValidator.validateUploadFileType(pngStream));
        assertEquals("image/png", exception.getDetectedType());
    }

    private InputStream buildZipInputStream() throws Exception {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        try (ZipOutputStream zipOutputStream = new ZipOutputStream(byteArrayOutputStream)) {
            zipOutputStream.putNextEntry(new ZipEntry("mtad.yaml"));
            zipOutputStream.write("ID: test".getBytes());
            zipOutputStream.closeEntry();
        }
        return new ByteArrayInputStream(byteArrayOutputStream.toByteArray());
    }
}
