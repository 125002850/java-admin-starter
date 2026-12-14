package com.oigit.admin.file;

import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.core.operator.OperatorContext;
import com.oigit.admin.file.app.FileAppService;
import com.oigit.admin.file.app.FileArchiveAppService;
import com.oigit.admin.file.domain.gateway.FileStorageGateway;
import com.oigit.admin.file.domain.model.StoredFile;
import com.oigit.admin.file.domain.service.FileObjectKeyPolicy;
import com.oigit.admin.file.dto.req.ArchiveDownloadFileReqDTO;
import com.oigit.admin.file.dto.req.ArchiveDownloadReqDTO;
import com.oigit.admin.file.enums.FileErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FileArchiveAppServiceTests {
    private final FileStorageGateway storage = mock(FileStorageGateway.class);
    private final FileObjectKeyPolicy keys = new FileObjectKeyPolicy(ZoneOffset.UTC, Clock.systemUTC());
    private final FileArchiveAppService service = new FileArchiveAppService(new FileAppService(storage, keys), keys);
    private final ArchiveDownloadReqDTO request = new ArchiveDownloadReqDTO();
    private final ArchiveDownloadFileReqDTO file = new ArchiveDownloadFileReqDTO();

    @BeforeEach
    void prepare() {
        OperatorContext.set(901L, "test", null);
        file.setObjectKey("source/a.txt");
        request.setFiles(List.of(file));
    }

    @AfterEach
    void clear() {
        OperatorContext.clear();
    }

    @Test
    void urlFailureCleansOnlyTheNewArchiveAndKeepsOriginalError() {
        when(storage.openStream("source/a.txt")).thenReturn(new ByteArrayInputStream(new byte[]{1}));
        when(storage.upload(any(), startsWith("file/archive/"), eq("application/zip"), anyLong(), endsWith(".zip")))
                .thenReturn(new StoredFile("file/archive/new.zip", "", "a.zip", "application/zip", 100));
        when(storage.buildTempUrl("file/archive/new.zip")).thenThrow(new IllegalStateException());
        doThrow(new IllegalStateException()).when(storage).delete("file/archive/new.zip");
        assertThatThrownBy(() -> service.download(request)).isInstanceOf(BizException.class)
                .extracting("errorCode").isEqualTo(FileErrorCode.TEMP_URL_GENERATE_FAILED);
        verify(storage).delete("file/archive/new.zip");
        verify(storage, never()).delete("source/a.txt");
    }

    @Test
    void missingSourceDoesNotPublishAPartialArchive() {
        when(storage.openStream("source/a.txt")).thenThrow(new BizException(FileErrorCode.FILE_NOT_FOUND));
        assertThatThrownBy(() -> service.download(request)).isInstanceOf(BizException.class)
                .extracting("errorCode").isEqualTo(FileErrorCode.FILE_NOT_FOUND);
        verify(storage, never()).upload(any(), any(), any(), anyLong(), any());
        verify(storage, never()).delete(any());
    }

    @Test
    void validatesAllKeysAndCountBeforeOpeningSources() {
        var invalid = new ArchiveDownloadFileReqDTO();
        invalid.setObjectKey("../invalid");
        request.setFiles(List.of(file, invalid));
        assertThatThrownBy(() -> service.download(request)).isInstanceOf(BizException.class)
                .extracting("errorCode").isEqualTo(FileErrorCode.INVALID_OBJECT_KEY);
        request.setFiles(Collections.nCopies(51, file));
        assertThatThrownBy(() -> service.download(request)).isInstanceOf(BizException.class)
                .extracting("errorCode").isEqualTo(FileErrorCode.ARCHIVE_FILE_COUNT_EXCEEDED);
        verifyNoInteractions(storage);
    }
}
