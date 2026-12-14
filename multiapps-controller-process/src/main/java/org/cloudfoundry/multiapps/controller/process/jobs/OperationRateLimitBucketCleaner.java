package org.cloudfoundry.multiapps.controller.process.jobs;

import java.text.MessageFormat;
import java.time.LocalDateTime;

import jakarta.inject.Inject;
import jakarta.inject.Named;

import org.cloudfoundry.multiapps.controller.core.util.ApplicationConfiguration;
import org.cloudfoundry.multiapps.controller.process.Messages;
import org.cloudfoundry.multiapps.controller.process.util.BucketStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Periodically deletes expired rows from the operation rate limit bucket table. bucket4j populates each row's expiry but never removes
 * expired rows on its own, so without this sweeper the table grows without bound as new spaces and users start operations.
 */
@Named
public class OperationRateLimitBucketCleaner implements Cleaner {

    private static final Logger LOGGER = LoggerFactory.getLogger(OperationRateLimitBucketCleaner.class);
    private static final int DELETE_BATCH_SIZE = 1000;
    private static final int MAX_ITERATIONS = 10000;

    private final ApplicationConfiguration applicationConfiguration;
    private final BucketStore bucketStore;

    @Inject
    public OperationRateLimitBucketCleaner(ApplicationConfiguration applicationConfiguration, BucketStore bucketStore) {
        this.applicationConfiguration = applicationConfiguration;
        this.bucketStore = bucketStore;
    }

    @Override
    public void execute(LocalDateTime expirationTime) {
        if (!applicationConfiguration.isOperationRateLimitingEnabled() && !applicationConfiguration.isFailedAuthRateLimitingEnabled()) {
            return;
        }
        LOGGER.info(Messages.STARTING_CLEAN_UP_OF_EXPIRED_OPERATION_RATE_LIMIT_BUCKETS);
        int totalDeleted = deleteExpiredBucketsInBatches();
        LOGGER.info(MessageFormat.format(Messages.DELETED_EXPIRED_OPERATION_RATE_LIMIT_BUCKETS_0, totalDeleted));
    }

    private int deleteExpiredBucketsInBatches() {
        int totalDeleted = 0;
        for (int iteration = 0; iteration < MAX_ITERATIONS; iteration++) {
            int deleted = bucketStore.removeExpiredEntries(DELETE_BATCH_SIZE);
            totalDeleted += deleted;
            if (deleted < DELETE_BATCH_SIZE) {
                break;
            }
        }
        return totalDeleted;
    }
}
