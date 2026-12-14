package com.oigit.admin.core.archive;

import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.core.exception.CommonErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ZipArchiveWriterTests {
    @TempDir Path dir;

    @Test
    void reservesGeneratedNamesAndKeepsDirectoryAndExtension() throws Exception {
        Path path = dir.resolve("a.zip");
        try (var zip = new ZipArchiveWriter(path, 4, CommonErrorCode.PARAM_ERROR)) {
            for (String name : List.of("d/a.pdf", "d/a.pdf", "d/a(2).pdf", "d/A.pdf")) {
                zip.add(name, new ByteArrayInputStream(new byte[]{1}));
            }
        }
        try (var zip = new ZipFile(path.toFile())) {
            assertThat(zip.stream().map(ZipEntry::getName)).containsExactly(
                    "d/a.pdf", "d/a(2).pdf", "d/a(2)(2).pdf", "d/A(3).pdf");
        }
    }

    @Test
    void limitsUncompressedBytesAcrossEntries() throws Exception {
        try (var zip = new ZipArchiveWriter(dir.resolve("b.zip"), 3, CommonErrorCode.PARAM_ERROR)) {
            zip.add("a", new ByteArrayInputStream(new byte[2]));
            assertThatThrownBy(() -> zip.add("b", new ByteArrayInputStream(new byte[2])))
                    .isInstanceOf(BizException.class);
        }
    }

    @Test
    void disallowsUnsafePaths() {
        for (String name : List.of("/a", "D:/a", "../a", "a/../b", "a\\..\\b", "a/.. /b", "a//b", ".")) {
            assertThat(ZipArchiveWriter.isRelativeName(name)).as(name).isFalse();
        }
    }
}
