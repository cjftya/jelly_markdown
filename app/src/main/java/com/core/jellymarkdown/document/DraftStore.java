package com.core.jellymarkdown.document;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** Worker-thread only. Each checkpoint belongs to one document and one saved state. */
final class DraftStore {
    private final File directory;

    DraftStore(File directory) {
        this.directory = directory;
    }

    private File file(String id) {
        return new File(directory, "draft-" + UUID.fromString(id) + ".bin");
    }

    void write(String id, String uri, String original, String edited) throws IOException {
        File target = file(id);
        File temp = File.createTempFile("draft-", ".tmp", directory);
        try {
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temp.toPath()))) {
                out.writeUTF(uri);
                writeText(out, original);
                writeText(out, edited);
            }
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp.toPath());
        }
    }

    String[] read(String id, String uri) throws IOException {
        File source = file(id);
        try (DataInputStream in = new DataInputStream(Files.newInputStream(source.toPath()))) {
            if (!uri.equals(in.readUTF())) throw new IOException("Draft URI mismatch");
            return new String[] {readText(in, source.length()), readText(in, source.length())};
        }
    }

    void delete(String id) throws IOException {
        if (id != null) Files.deleteIfExists(file(id).toPath());
    }

    private static void writeText(DataOutputStream out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readText(DataInputStream in, long size) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > size) throw new IOException("Invalid draft length");
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
