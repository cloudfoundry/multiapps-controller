package org.cloudfoundry.multiapps.controller.persistence.services;

import java.io.InputStream;

@FunctionalInterface
public interface UploadContentValidator {

    void validate(InputStream content) throws FileStorageException;

}
