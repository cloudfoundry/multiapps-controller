package org.cloudfoundry.multiapps.controller.core.validators.parameters;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.MessageFormat;
import java.util.function.Consumer;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.apache.tika.Tika;
import org.cloudfoundry.multiapps.common.ParsingException;
import org.cloudfoundry.multiapps.common.SLException;
import org.cloudfoundry.multiapps.controller.core.Messages;
import org.cloudfoundry.multiapps.controller.core.helpers.DescriptorParserFacadeFactory;
import org.cloudfoundry.multiapps.controller.core.validators.parameters.exception.UnsupportedFileTypeException;
import org.cloudfoundry.multiapps.controller.persistence.services.FileService;
import org.cloudfoundry.multiapps.controller.persistence.services.FileStorageException;
import org.cloudfoundry.multiapps.controller.persistence.stream.DBInputStream;

@Named
public class FileMimeTypeValidator {

    private static final String APPLICATION_OCTET_STREAM_MIME_TYPE = "application/octet-stream";
    private static final String APPLICATION_ZIP_MIME_TYPE = "application/zip";
    private static final String TEXT_PLAIN_MIME_TYPE = "text/plain";
    private static final Tika mimeTypeDetector = new Tika();
    private final DescriptorParserFacadeFactory descriptorParserFactory;
    private final FileService fileService;

    @Inject
    public FileMimeTypeValidator(FileService fileService, DescriptorParserFacadeFactory descriptorParserFactory) {
        this.fileService = fileService;
        this.descriptorParserFactory = descriptorParserFactory;
    }

    public void validateFileType(String spaceGuid, String appArchiveId, Consumer<String> stepLogger) {
        try (InputStream fileInputStream = getInputStreamToValidate(fileService.openInputStream(spaceGuid, appArchiveId))) {
            validateInputStreamMimeType(fileInputStream, stepLogger);
        } catch (FileStorageException | IOException e) {
            throw new SLException(e);
        }
    }

    public String validateArchiveFileType(String spaceGuid, String appArchiveId) {
        try (InputStream fileInputStream = getInputStreamToValidate(fileService.openInputStream(spaceGuid, appArchiveId))) {
            String detectedType = getFileMimeType(fileInputStream);
            if (!isArchiveMimeType(detectedType)) {
                throw new UnsupportedFileTypeException(detectedType);
            }
            return detectedType;
        } catch (FileStorageException | IOException e) {
            throw new SLException(e);
        }
    }

    public String validateArchiveFileType(InputStream content) {
        try {
            String detectedType = getFileMimeType(content);
            if (!isArchiveMimeType(detectedType)) {
                throw new UnsupportedFileTypeException(detectedType);
            }
            return detectedType;
        } catch (IOException e) {
            throw new SLException(e);
        }
    }

    public String validateUploadFileType(InputStream content) {
        try {
            String detectedType = getFileMimeType(content);
            if (!isArchiveMimeType(detectedType) && !TEXT_PLAIN_MIME_TYPE.equals(detectedType)) {
                throw new UnsupportedFileTypeException(detectedType);
            }
            return detectedType;
        } catch (IOException e) {
            throw new SLException(e);
        }
    }

    private InputStream getInputStreamToValidate(InputStream stream) {
        return (stream instanceof DBInputStream) ? stream : new BufferedInputStream(stream);
    }

    private void validateInputStreamMimeType(InputStream uploadedFileInputStream, Consumer<String> stepLogger) throws IOException {
        String detectedType = getFileMimeType(uploadedFileInputStream);

        if (TEXT_PLAIN_MIME_TYPE.equals(detectedType)) {
            validateYamlFile(uploadedFileInputStream, stepLogger);
        } else if (!isArchiveMimeType(detectedType)) {
            stepLogger.accept(MessageFormat.format(Messages.UNSUPPORTED_FILE_FORMAT, detectedType));
        }
    }

    private boolean isArchiveMimeType(String detectedType) {
        return APPLICATION_ZIP_MIME_TYPE.equals(detectedType) || APPLICATION_OCTET_STREAM_MIME_TYPE.equals(detectedType);
    }

    private String getFileMimeType(InputStream uploadedFileInputStream) throws IOException {
        return mimeTypeDetector.detect(uploadedFileInputStream);
    }

    private void validateYamlFile(InputStream uploadedFileInputStream, Consumer<String> stepLogger) {
        try {
            descriptorParserFactory.getInstanceWithDisabledDuplicateKeys()
                                   .parseExtensionDescriptor(uploadedFileInputStream);
        } catch (ParsingException e) {
            stepLogger.accept(Messages.EXTENSION_DESCRIPTORS_COULD_NOT_BE_PARSED_TO_VALID_YAML);
            stepLogger.accept(e.getMessage());
        }
    }

}