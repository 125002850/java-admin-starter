package com.oigit.admin.core.archive;

import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.core.exception.ErrorCode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 按输入字节累计限额。调用者负责关闭源流和清理目标文件。 */
public final class ZipArchiveWriter implements AutoCloseable {
    private final ZipOutputStream zip;
    private final Set<String> used = new HashSet<>();
    private final byte[] buffer = new byte[64 * 1024];
    private final ErrorCode sizeError;
    private long remaining;

    public ZipArchiveWriter(Path target, long maxBytes, ErrorCode sizeError) throws IOException {
        this.zip = new ZipOutputStream(Files.newOutputStream(target));
        this.remaining = maxBytes;
        this.sizeError = sizeError;
    }

    public void add(String name, InputStream source) throws IOException {
        if (!isRelativeName(name)) {
            throw new IOException("非法 ZIP 条目路径");
        }
        zip.putNextEntry(new ZipEntry(uniqueName(name)));
        int read;
        while ((read = source.read(buffer)) != -1) {
            if (read > remaining) {
                throw new BizException(sizeError);
            }
            zip.write(buffer, 0, read);
            remaining -= read;
        }
        zip.closeEntry();
    }

    public static boolean isRelativeName(String name) {
        if (name == null || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0
                || name.chars().anyMatch(Character::isISOControl)) {
            return false;
        }
        for (String part : name.split("/", -1)) {
            if (part.isBlank() || part.equals(".") || part.equals("..") || !part.equals(part.strip())) {
                return false;
            }
        }
        return true;
    }

    private String uniqueName(String name) {
        int dot = name.lastIndexOf('.');
        int split = dot <= name.lastIndexOf('/') + 1 || dot == name.length() - 1 ? name.length() : dot;
        String candidate = name;
        // 生成的后缀也必须占位，例如 a.pdf、a.pdf、a(2).pdf。
        for (int index = 2; !used.add(candidate.toLowerCase(Locale.ROOT)); index++) {
            candidate = name.substring(0, split) + "(" + index + ")" + name.substring(split);
        }
        return candidate;
    }

    @Override
    public void close() throws IOException {
        zip.close();
    }
}
