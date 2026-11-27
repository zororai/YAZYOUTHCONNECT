package com.yaz.youthconnect.common;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Replacement for Django's FileSystemStorage + ImageField.
 * Files are saved under {@code app.media.root} and the DB stores the relative
 * name (e.g. "users/profile_images/photo.jpg"), exactly like Django does,
 * so both apps can share the same media folder.
 */
@Component
public class MediaStorage {

    private static final String ALPHANUM = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Path root;
    private final String mediaUrl;

    public MediaStorage(@Value("${app.media.root}") String root, @Value("${app.media.url}") String mediaUrl) {
        this.root = Paths.get(root).toAbsolutePath().normalize();
        this.mediaUrl = mediaUrl.endsWith("/") ? mediaUrl : mediaUrl + "/";
    }

    public Path getRoot() {
        return root;
    }

    /**
     * Save an upload into {@code uploadTo} (e.g. "users/profile_images/") and
     * return the relative name to store in the database.
     */
    public String save(MultipartFile file, String uploadTo) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        try (InputStream in = file.getInputStream()) {
            return save(in, file.getOriginalFilename(), uploadTo);
        } catch (IOException e) {
            throw new ApiException(500, "Could not store the uploaded file.");
        }
    }

    public String save(InputStream in, String originalName, String uploadTo) throws IOException {
        String dir = uploadTo == null ? "" : uploadTo.replace('\\', '/');
        if (!dir.isEmpty() && !dir.endsWith("/")) {
            dir += "/";
        }
        String name = validName(originalName == null ? "file" : Paths.get(originalName).getFileName().toString());
        Path targetDir = root.resolve(dir).normalize();
        if (!targetDir.startsWith(root)) {
            throw ApiException.badRequest("Invalid upload path.");
        }
        Files.createDirectories(targetDir);

        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            ext = name.substring(dot);
        }
        String candidate = name;
        while (Files.exists(targetDir.resolve(candidate))) {
            candidate = base + "_" + randomSuffix() + ext;
        }
        Files.copy(in, targetDir.resolve(candidate), StandardCopyOption.REPLACE_EXISTING);
        return dir + candidate;
    }

    /** Apply an {@link FieldErrors.ImageUpdate}: returns the name to store (unchanged, new, or null). */
    public String apply(FieldErrors.ImageUpdate update, String current, String uploadTo) {
        if (update == null || !update.change()) {
            return current;
        }
        return update.file() == null ? null : save(update.file(), uploadTo);
    }

    public void delete(String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        try {
            Path p = root.resolve(name).normalize();
            if (p.startsWith(root)) {
                Files.deleteIfExists(p);
            }
        } catch (IOException ignored) {
            // best effort, like Django's storage.delete
        }
    }

    /** Relative URL, e.g. "/media/users/profile_images/a.jpg" (DRF without request context). */
    public String relativeUrl(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return mediaUrl + name;
    }

    /** Absolute URL, e.g. "http://host/media/..." (DRF ImageField with request context). */
    public String url(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            return ServletUriComponentsBuilder.fromCurrentContextPath().path(mediaUrl + name).build().toUriString();
        } catch (IllegalStateException noRequest) {
            return relativeUrl(name);
        }
    }

    /** Django's get_valid_name: spaces to underscores, drop unsafe characters. */
    static String validName(String name) {
        String s = name.trim().replace(' ', '_').replaceAll("(?u)[^-\\w.]", "");
        return s.isEmpty() || s.equals(".") || s.equals("..") ? "file" : s;
    }

    private static String randomSuffix() {
        StringBuilder sb = new StringBuilder(7);
        for (int i = 0; i < 7; i++) {
            sb.append(ALPHANUM.charAt(RANDOM.nextInt(ALPHANUM.length())));
        }
        return sb.toString();
    }
}
