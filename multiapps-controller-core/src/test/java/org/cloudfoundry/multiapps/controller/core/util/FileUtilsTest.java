package org.cloudfoundry.multiapps.controller.core.util;

import org.cloudfoundry.multiapps.common.SLException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileUtilsTest {

    @ParameterizedTest
    @ValueSource(strings = { "config.mtaext", "descriptor.yaml", "descriptor.yml", "CONFIG.MTAEXT", "descriptor.YML" })
    void testValidateDescriptorFileExtensionAllowed(String fileName) {
        assertDoesNotThrow(() -> FileUtils.validateDescriptorFileExtension(fileName));
    }

    @ParameterizedTest
    @ValueSource(strings = { "example.mtar", "EXAMPLE.MTAR", "malware.exe", "archive.zip", "script.sh", "payload.jar",
                             "config.mtaext.exe" })
    void testValidateDescriptorFileExtensionDisallowed(String fileName) {
        assertThrows(SLException.class, () -> FileUtils.validateDescriptorFileExtension(fileName));
    }

    @ParameterizedTest
    @ValueSource(strings = { "noextension", "descriptor." })
    void testValidateDescriptorFileExtensionMissing(String fileName) {
        assertThrows(SLException.class, () -> FileUtils.validateDescriptorFileExtension(fileName));
    }
}
