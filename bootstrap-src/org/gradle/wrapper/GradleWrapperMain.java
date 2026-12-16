package org.gradle.wrapper;

import java.io.*;
import java.net.URI;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Small, self-contained Gradle CLI bootstrap for this source delivery.
 * Downloads the Gradle version specified in gradle-wrapper.properties over HTTPS
 * on first use; then launches Gradle with all command-line arguments unchanged.
 */
public final class GradleWrapperMain {
    public static void main(String[] args) throws Exception {
        Path project = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(project.resolve("gradle/wrapper/gradle-wrapper.properties"))) {
            props.load(in);
        }
        URI url = URI.create(props.getProperty("distributionUrl"));
        if (!"https".equalsIgnoreCase(url.getScheme()) ||
                !"services.gradle.org".equalsIgnoreCase(url.getHost()))
            throw new IllegalStateException("Gradle URL musí být https://services.gradle.org/...");
        String zipName = Paths.get(url.getPath()).getFileName().toString();
        if (!zipName.matches("gradle-[0-9.]+-bin\\.zip"))
            throw new IllegalStateException("Nepodporovaný Gradle ZIP");
        String version = zipName.replace("-bin.zip", "");
        String gradleHome = System.getenv("GRADLE_USER_HOME");
        if (gradleHome == null || gradleHome.isBlank())
            gradleHome = System.getProperty("user.home") + File.separator + ".gradle";
        Path cache = Paths.get(gradleHome,"wrapper","dists","eltar-mail",version);
        Files.createDirectories(cache);
        boolean win = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        Path gradle = cache.resolve(version).resolve("bin").resolve(win ? "gradle.bat" : "gradle");
        try (FileChannel channel = FileChannel.open(cache.resolve(".install.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock lock = channel.lock()) {
            if (!Files.isRegularFile(gradle)) {
                System.out.println("ELTAR Mail: první spuštění – stahuji Gradle " + version + " ...");
                Path zip = cache.resolve(zipName + ".partial");
                try (InputStream in = url.toURL().openStream()) {
                    Files.copy(in, zip, StandardCopyOption.REPLACE_EXISTING);
                }
                Path target = cache.resolve(version);
                Files.createDirectories(target);
                try (ZipInputStream zin = new ZipInputStream(Files.newInputStream(zip))) {
                    ZipEntry item;
                    while ((item = zin.getNextEntry()) != null) {
                        if (!item.getName().startsWith(version + "/"))
                            throw new IOException("Neočekávaný soubor v archivu.");
                        Path output = cache.resolve(item.getName()).normalize();
                        if (!output.startsWith(cache)) throw new IOException("Neplatná cesta v archivu.");
                        if (item.isDirectory()) Files.createDirectories(output);
                        else {
                            Files.createDirectories(output.getParent());
                            Files.copy(zin, output, StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                }
                Files.deleteIfExists(zip);
                if (!Files.isRegularFile(gradle)) throw new IOException("Gradle v archivu nenalezen.");
                gradle.toFile().setExecutable(true);
            }
        }
        ArrayList<String> cmd = new ArrayList<>();
        if (win) { cmd.add("cmd.exe"); cmd.add("/d"); cmd.add("/c"); }
        cmd.add(gradle.toAbsolutePath().toString());
        Collections.addAll(cmd,args);
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(project.toFile()).inheritIO();
        Process p = pb.start();
        System.exit(p.waitFor());
    }
}
