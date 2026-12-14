package com.oigit.admin.file;

import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.core.exception.CommonErrorCode;
import com.oigit.admin.file.domain.model.StoredFile;
import com.oigit.admin.file.app.FileAppService;
import com.oigit.admin.file.domain.gateway.FileStorageGateway;
import com.oigit.admin.file.domain.service.FileObjectKeyPolicy;
import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class FileUploadRollbackTests {
    private final FileStorageGateway storage = mock(FileStorageGateway.class);
    private final FileAppService files = new FileAppService(storage,
            new FileObjectKeyPolicy(ZoneOffset.UTC, Clock.systemUTC()));
    private final StoredFile stored = new StoredFile("attachment/1/new.txt", "url", "a.txt", "text/plain", 1);
    private TransactionTemplate transaction;

    private StoredFile upload() {
        return files.uploadWithRollbackCleanup(new ByteArrayInputStream(new byte[]{1}), 1,
                "attachment/1", "a.txt", "text/plain");
    }

    @BeforeEach void prepare() {
        transaction = new TransactionTemplate(new DataSourceTransactionManager(new DriverManagerDataSource(
                "jdbc:h2:mem:file-rollback;DB_CLOSE_DELAY=-1", "sa", "")));
        when(storage.upload(any(), startsWith("attachment/1/"), eq("text/plain"), eq(1L), eq("a.txt"))).thenReturn(stored);
    }

    @Test void commitKeepsUploadedFile() {
        var result = transaction.execute(status -> upload());
        assertThat(result).isSameAs(stored);
        verify(storage, never()).delete(anyString());
    }

    @Test void permissionFailureDeletesOnlyNewFileAfterRollback() {
        var denied = new BizException(CommonErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> transaction.execute(status -> {
            upload();
            verify(storage, never()).delete(anyString());
            throw denied;
        })).isSameAs(denied);
        verify(storage).delete(stored.getObjectKey());
    }

    @Test void outerRollbackCleansEvenAfterUploadMethodReturnedNormally() {
        transaction.executeWithoutResult(status -> {
            upload();
            status.setRollbackOnly();
            verify(storage, never()).delete(anyString());
        });
        verify(storage).delete(stored.getObjectKey());
    }

    @Test void beforeCommitFailureAlsoCleansFile() {
        var failure = new IllegalStateException("commit preparation failed");
        assertThatThrownBy(() -> transaction.execute(status -> {
            upload();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void beforeCommit(boolean readOnly) { throw failure; }
            });
            return null;
        })).isSameAs(failure);
        verify(storage).delete(stored.getObjectKey());
    }

    @Test void cleanupFailureDoesNotReplacePermissionFailure() {
        doThrow(new IllegalStateException("storage unavailable")).when(storage).delete(stored.getObjectKey());
        var denied = new BizException(CommonErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> transaction.execute(status -> {
            upload();
            throw denied;
        })).isSameAs(denied);
        verify(storage).delete(stored.getObjectKey());
    }

    @Test void missingTransactionFailsBeforeUpload() {
        assertThatThrownBy(() -> upload())
                .isInstanceOf(BizException.class);
        verify(storage, never()).upload(any(), any(), any(), anyLong(), any());
    }

    @Test void uploadFailureDoesNotDeleteUnknownFile() {
        var failure = new BizException(CommonErrorCode.FAILED);
        when(storage.upload(any(), startsWith("attachment/1/"), eq("text/plain"), eq(1L), eq("a.txt"))).thenThrow(failure);
        assertThatThrownBy(() -> transaction.execute(status -> upload()))
                .isSameAs(failure);
        verify(storage, never()).delete(anyString());
    }

    @Test void unknownTransactionOutcomeDoesNotDeletePossiblyCommittedFile() {
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            upload();
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    callback -> callback.afterCompletion(TransactionSynchronization.STATUS_UNKNOWN));
            verify(storage, never()).delete(anyString());
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }
}
