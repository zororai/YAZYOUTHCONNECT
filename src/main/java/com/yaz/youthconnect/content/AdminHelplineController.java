package com.yaz.youthconnect.content;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.security.AdminModule;
import com.yaz.youthconnect.security.SuperuserOnly;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

import tools.jackson.databind.ObjectMapper;

/** Helpline + social links (module "helpline_management") and CKEditor image upload. */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminHelplineController {

    record SocialLinkBody(Long id, String url, Boolean is_active) {
    }

    record HelplineBody(String title, String description, List<SocialLinkBody> social_links) {
    }

    record ImageBody(@Schema(type = "string", format = "binary", requiredMode = Schema.RequiredMode.REQUIRED)
                     String image) {
    }

    private final HelplineRepository helplines;
    private final SocialLinkRepository socialLinks;
    private final CkeditorImageRepository images;
    private final ContentMapper mapper;
    private final MediaStorage media;
    private final ObjectMapper json;

    public AdminHelplineController(HelplineRepository helplines, SocialLinkRepository socialLinks,
                                   CkeditorImageRepository images, ContentMapper mapper, MediaStorage media,
                                   ObjectMapper json) {
        this.helplines = helplines;
        this.socialLinks = socialLinks;
        this.images = images;
        this.mapper = mapper;
        this.media = media;
        this.json = json;
    }

    @Tag(name = "Admin - Helpline")
    @AdminModule("helpline_management")
    @GetMapping("/helplines/")
    @Operation(summary = "Helpline details with all social links")
    public ResponseEntity<Object> get() {
        Optional<Helpline> helpline = helplines.findFirstByOrderByCreatedAtDesc();
        if (helpline.isEmpty()) {
            return ApiResponse.failure(404).message("Helpline details not found.").data(Map.of())
                    .withoutStatusCode().build();
        }
        Helpline h = helpline.get();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", h.getId());
        data.put("title", h.getTitle());
        data.put("description", h.getDescription());
        data.put("created_at", Json.dt(h.getCreatedAt()));
        data.put("social_links_data", socialLinks.findAllByOrderByCreatedAtDesc().stream()
                .map(mapper::socialLink).toList());
        return ApiResponse.admin(200, "Helpline details retrieved successfully.", data);
    }

    @Tag(name = "Admin - Helpline")
    @AdminModule("helpline_management")
    @PutMapping("/helplines/update/")
    @Transactional
    @Operation(summary = "Update helpline title/description and social links (by id)",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = HelplineBody.class))))
    public ResponseEntity<Object> update(RequestData data) {
        Optional<Helpline> helpline = helplines.findFirstByOrderByCreatedAtDesc();
        if (helpline.isEmpty()) {
            return ApiResponse.failure(404).message("Helpline details not found.").data(Map.of())
                    .withoutStatusCode().build();
        }
        Helpline h = helpline.get();
        FieldErrors e = new FieldErrors();
        String title = e.string(data, "title", false, true, 255, true);
        String description = e.string(data, "description", false, true, 0, true);
        e.throwIfAny();
        if (data.has("title")) {
            h.setTitle(title);
        }
        if (data.has("description")) {
            h.setDescription(description);
        }
        helplines.save(h);

        for (Object item : socialLinksPayload(data)) {
            if (!(item instanceof Map<?, ?> raw)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            RequestData link = RequestData.of((Map<String, Object>) raw);
            Long id = link.getLong("id");
            if (id == null) {
                continue;
            }
            socialLinks.findById(id).ifPresent(s -> {
                FieldErrors le = new FieldErrors();
                String url = le.url(link, "url", true, 200, true);
                Boolean active = le.bool(link, "is_active");
                le.throwIfAny();
                if (url != null) {
                    s.setUrl(url);
                }
                if (active != null) {
                    s.setActive(active);
                }
                socialLinks.save(s);
            });
        }
        return ApiResponse.admin(200, "Helpline and social links updated successfully.");
    }

    private List<Object> socialLinksPayload(RequestData data) {
        Object raw = data.get("social_links");
        if (raw instanceof List<?> list) {
            return List.copyOf(list);
        }
        if (raw instanceof String s && !s.isBlank()) {
            try {
                Object parsed = json.readValue(s, Object.class);
                if (parsed instanceof List<?> list) {
                    return List.copyOf(list);
                }
            } catch (Exception ignored) {
                // not JSON: nothing to update
            }
        }
        return List.of();
    }

    @Tag(name = "Admin - Images")
    @SuperuserOnly
    @PostMapping("/upload-image/")
    @Operation(summary = "Upload an image for the rich text editor (superuser only)",
            requestBody = @RequestBody(content = @Content(mediaType = "multipart/form-data",
                    schema = @Schema(implementation = ImageBody.class))))
    public ResponseEntity<Object> uploadImage(RequestData data) {
        if (!data.hasFile("image")) {
            return ApiResponse.failure(400).message("No image provided.").withoutStatusCode().build();
        }
        CkeditorImage image = new CkeditorImage();
        image.setImage(media.save(data.getFile("image"), "images/"));
        images.save(image);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", image.getId());
        body.put("image_url", media.url(image.getImage()));
        return ApiResponse.admin(201, "Image uploaded successfully.", body);
    }
}
