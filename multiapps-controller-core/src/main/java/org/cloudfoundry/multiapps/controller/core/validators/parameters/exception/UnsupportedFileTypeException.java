package org.cloudfoundry.multiapps.controller.core.validators.parameters.exception;

import java.text.MessageFormat;

import org.cloudfoundry.multiapps.common.SLException;
import org.cloudfoundry.multiapps.controller.core.Messages;

public class UnsupportedFileTypeException extends SLException {

    private final String detectedType;

    public UnsupportedFileTypeException(String detectedType) {
        super(MessageFormat.format(Messages.UNSUPPORTED_FILE_FORMAT, detectedType));
        this.detectedType = detectedType;
    }

    public String getDetectedType() {
        return detectedType;
    }
}
