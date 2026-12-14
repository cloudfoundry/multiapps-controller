package org.cloudfoundry.multiapps.controller.process.jobs;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import org.cloudfoundry.multiapps.controller.core.util.ApplicationConfiguration;
import org.cloudfoundry.multiapps.controller.process.util.BucketStore;

class OperationRateLimitBucketCleanerTest {

    private static final int BATCH_SIZE = 1000;
    private static final LocalDateTime EXPIRATION_TIME = LocalDateTime.now();

    @Mock
    private ApplicationConfiguration applicationConfiguration;
    @Mock
    private BucketStore bucketStore;
    @InjectMocks
    private OperationRateLimitBucketCleaner cleaner;

    @BeforeEach
    void setUp() throws Exception {
        MockitoAnnotations.openMocks(this)
                          .close();
    }

    @Test
    void testDoesNothingWhenRateLimitingDisabled() {
        when(applicationConfiguration.isOperationRateLimitingEnabled()).thenReturn(false);
        when(applicationConfiguration.isFailedAuthRateLimitingEnabled()).thenReturn(false);

        cleaner.execute(EXPIRATION_TIME);

        verifyNoInteractions(bucketStore);
    }

    @Test
    void testDeletesInASingleBatchWhenFewerThanBatchSizeExpired() {
        when(applicationConfiguration.isOperationRateLimitingEnabled()).thenReturn(true);
        when(bucketStore.removeExpiredEntries(BATCH_SIZE)).thenReturn(0);

        cleaner.execute(EXPIRATION_TIME);

        verify(bucketStore, times(1)).removeExpiredEntries(BATCH_SIZE);
    }

    @Test
    void testKeepsDeletingUntilBatchNotFull() {
        when(applicationConfiguration.isOperationRateLimitingEnabled()).thenReturn(true);
        when(bucketStore.removeExpiredEntries(BATCH_SIZE)).thenReturn(BATCH_SIZE, 30);

        cleaner.execute(EXPIRATION_TIME);

        verify(bucketStore, times(2)).removeExpiredEntries(BATCH_SIZE);
    }
}
