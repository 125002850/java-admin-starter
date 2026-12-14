package com.oigit.admin.file.app;

import com.oigit.admin.core.archive.ZipArchiveWriter;
import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.core.exception.CommonErrorCode;
import com.oigit.admin.core.operator.OperatorContext;
import com.oigit.admin.file.domain.model.StoredFile;
import com.oigit.admin.file.domain.service.FileObjectKeyPolicy;
import com.oigit.admin.file.dto.req.ArchiveDownloadFileReqDTO;
import com.oigit.admin.file.dto.req.ArchiveDownloadReqDTO;
import com.oigit.admin.file.dto.rsp.ArchiveDownloadRspDTO;
import com.oigit.admin.file.enums.FileErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** 文件管理入口拥有全库文件权限。业务入口复用时须先按业务记录批量鉴权，再由服务端组装对象键。 */
@Service
public class FileArchiveAppService {
    private static final Logger log = LoggerFactory.getLogger(FileArchiveAppService.class);
    private static final long MAX_BYTES = 200L * 1024 * 1024;
    private static final String CONTENT_TYPE = "application/zip";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final FileAppService files;
    private final FileObjectKeyPolicy keys;

    public FileArchiveAppService(FileAppService files, FileObjectKeyPolicy keys) {
        this.files = files;
        this.keys = keys;
    }

    public ArchiveDownloadRspDTO download(ArchiveDownloadReqDTO request) {
        Long operator = OperatorContext.getOperatorId();
        if (operator == null || operator <= 0) {
            throw new BizException(CommonErrorCode.UNAUTHORIZED);
        }
        if (request.getFiles() == null || request.getFiles().isEmpty()) {
            throw new BizException(FileErrorCode.ARCHIVE_FILES_EMPTY);
        }
        if (request.getFiles().size() > 50) {
            throw new BizException(FileErrorCode.ARCHIVE_FILE_COUNT_EXCEEDED);
        }
        String name = archiveName(request.getFileName());
        var entries = request.getFiles().stream().map(this::entry).toList();
        Path temp = null;
        try {
            temp = Files.createTempFile("oig-archive-", ".zip");
            try (var zip = new ZipArchiveWriter(temp, MAX_BYTES, FileErrorCode.ARCHIVE_SIZE_EXCEEDED)) {
                for (var entry : entries) {
                    try (InputStream input = files.openDownloadStream(entry.key())) {
                        zip.add(entry.name(), input);
                    }
                }
            }
            return store(temp, name);
        } catch (IOException ex) {
            throw new BizException(FileErrorCode.ARCHIVE_FAILED);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ex) {
                    log.warn("临时压缩包清理失败", ex);
                }
            }
        }
    }

    private ArchiveDownloadRspDTO store(Path path, String name) throws IOException {
        StoredFile stored = null;
        try {
            try (InputStream input = Files.newInputStream(path)) {
                stored = files.store(input, Files.size(path), "file/archive", null, name, CONTENT_TYPE);
            }
            String key = stored.getObjectKey();
            return new ArchiveDownloadRspDTO(name, key, files.fetchTempUrl(key), CONTENT_TYPE, stored.getSize());
        } catch (IOException | RuntimeException failure) {
            if (stored != null) {
                try {
                    files.delete(stored.getObjectKey());
                } catch (RuntimeException cleanup) {
                    log.warn("压缩包清理失败，objectKey={}", stored.getObjectKey(), cleanup);
                }
            }
            throw failure;
        }
    }

    private Entry entry(ArchiveDownloadFileReqDTO file) {
        if (file == null) {
            throw new BizException(FileErrorCode.ARCHIVE_FILES_EMPTY);
        }
        String key = keys.normalizeObjectKey(file.getObjectKey());
        String name = StringUtils.hasText(file.getEntryName())
                ? file.getEntryName().replace('\\', '/') : key.substring(key.lastIndexOf('/') + 1);
        if (name.length() > 200 || !ZipArchiveWriter.isRelativeName(name)) {
            throw new BizException(FileErrorCode.INVALID_ARCHIVE_ENTRY_NAME);
        }
        return new Entry(key, name);
    }

    private String archiveName(String requested) {
        if (!StringUtils.hasText(requested)) {
            return "文件打包-" + LocalDateTime.now().format(TIME) + ".zip";
        }
        String name = requested.trim();
        if (name.contains("/") || !ZipArchiveWriter.isRelativeName(name) || ".zip".equalsIgnoreCase(name)) {
            throw new BizException(FileErrorCode.INVALID_ARCHIVE_FILE_NAME);
        }
        String result = name.toLowerCase(Locale.ROOT).endsWith(".zip") ? name : name + ".zip";
        if (result.length() > 200) {
            throw new BizException(FileErrorCode.INVALID_ARCHIVE_FILE_NAME);
        }
        return result;
    }

    private record Entry(String key, String name) {}
}
