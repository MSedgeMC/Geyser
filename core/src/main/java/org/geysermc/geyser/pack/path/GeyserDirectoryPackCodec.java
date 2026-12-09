/*
 * Copyright (c) 2026 GeyserMC. http://geysermc.org
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 *
 * @author GeyserMC
 * @link https://github.com/GeyserMC/Geyser
 */

package org.geysermc.geyser.pack.path;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.geysermc.geyser.GeyserImpl;
import org.geysermc.geyser.api.pack.PathPackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.registry.loader.ResourcePackLoader;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * A pack codec for an unpacked resource pack directory. Bedrock clients can only
 * download resource packs as an archive, so the directory is zipped on demand -
 * once - and the resulting archive is used for every client that requests it.
 * <p>
 * The directory is treated exactly like a zip file with the same contents: the
 * manifest may be located anywhere inside it, and all files are stored relative
 * to the directory root.
 */
public class GeyserDirectoryPackCodec extends PathPackCodec {
    /**
     * Fixed entry timestamp so that zipping the same directory twice produces
     * the same archive.
     */
    private static final long ENTRY_TIME = 0L;

    private final Path directory;

    private Path zipFile;
    private FileTime lastModified;

    private byte[] sha256;
    private long size = -1;

    public GeyserDirectoryPackCodec(@NonNull Path directory) {
        this.directory = directory;
    }

    @Override
    public @NonNull Path path() {
        this.checkLastModified();
        return this.directory;
    }

    @Override
    public byte @NonNull [] sha256() {
        this.checkLastModified();
        if (this.sha256 != null) {
            return this.sha256;
        }

        try {
            return this.sha256 = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(this.zip()));
        } catch (Exception e) {
            throw new RuntimeException("Could not calculate pack hash", e);
        }
    }

    @Override
    public long size() {
        this.checkLastModified();
        if (this.size != -1) {
            return this.size;
        }

        try {
            return this.size = Files.size(this.zip());
        } catch (IOException e) {
            throw new RuntimeException("Could not get file size of pack " + this.directory, e);
        }
    }

    @Override
    public @NonNull SeekableByteChannel serialize() throws IOException {
        return FileChannel.open(this.zip(), StandardOpenOption.READ);
    }

    @Override
    protected ResourcePack.@NonNull Builder createBuilder() {
        return ResourcePackLoader.readPack(this.directory);
    }

    @Override
    protected @NonNull ResourcePack create() {
        return createBuilder().build();
    }

    /**
     * Zips the directory, if it hasn't been zipped yet.
     *
     * @return the path of the archive holding the directory's contents
     * @throws IOException if the directory could not be read or zipped
     */
    private synchronized @NonNull Path zip() throws IOException {
        if (this.zipFile != null) {
            return this.zipFile;
        }

        Path zip = Files.createTempFile("geyser-pack-", ".zip");
        zip.toFile().deleteOnExit();
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip));
             Stream<Path> stream = Files.walk(this.directory)) {
            List<Path> files = stream.filter(Files::isRegularFile)
                    .sorted(Comparator.comparing(file -> this.directory.relativize(file).toString()))
                    .toList();

            for (Path file : files) {
                String name = this.directory.relativize(file).toString().replace('\\', '/');
                ZipEntry entry = new ZipEntry(name);
                entry.setTime(ENTRY_TIME);
                out.putNextEntry(entry);
                Files.copy(file, out);
                out.closeEntry();
            }
        } catch (IOException e) {
            Files.deleteIfExists(zip);
            throw e;
        }

        return this.zipFile = zip;
    }

    /**
     * Warns when the directory changed after it was zipped, mirroring
     * {@link GeyserPathPackCodec#checkLastModified()}.
     */
    private void checkLastModified() {
        try {
            FileTime lastModified = Files.getLastModifiedTime(this.directory);
            if (this.lastModified == null) {
                this.lastModified = lastModified;
                return;
            }

            if (lastModified.toInstant().isAfter(this.lastModified.toInstant())) {
                GeyserImpl.getInstance().getLogger().warning("Detected a change in the resource pack " + this.directory + ". This is likely to cause undefined behavior for new clients joining. It is suggested you restart Geyser.");
                this.lastModified = lastModified;
                this.sha256 = null;
                this.size = -1;
                // The old archive stays around (and is deleted on exit); a new one is
                // created on the next request so that open channels remain valid.
                this.zipFile = null;
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
