package com.yaz.youthconnect.users;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiException;
import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Crud;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.AdminModule;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** App user management (module "user_management"). Staff accounts are excluded. */
@RestController
@RequestMapping("/api/v1/admin/users")
@AdminModule("user_management")
@Tag(name = "Admin - Users")
public class AdminUserController {

    record ToggleBody(@Schema(description = "false = block, true = unblock") Boolean is_active) {
    }

    private final UserRepository users;
    private final MediaStorage media;

    public AdminUserController(UserRepository users, MediaStorage media) {
        this.users = users;
        this.media = media;
    }

    private static Specification<User> notStaff() {
        return (root, q, cb) -> cb.isFalse(root.get("isStaff"));
    }

    /** UserListSerializer. */
    private Map<String, Object> row(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("profile_image", media.url(u.getProfileImage()));
        m.put("full_name", u.getFullName());
        m.put("email", u.getEmail());
        m.put("country_code", u.getCountryCode());
        m.put("phone_number", u.getPhoneNumber());
        m.put("is_active", u.isActive());
        m.put("is_verified", u.isVerified());
        m.put("created_at", Json.dt(u.getCreatedAt()));
        return m;
    }

    @GetMapping("/")
    @Operation(summary = "List app users (?search, ?is_active, ?start_date, ?end_date, ?page, ?page_size)")
    public ResponseEntity<Object> list(HttpServletRequest request) {
        Specification<User> spec = notStaff()
                .and(Specs.bool(request, "is_active", "isActive"))
                .and(Specs.search(request, "fullName", "email", "phoneNumber"))
                .and(Specs.createdBetween(request));
        return Crud.page(users, spec, Crud.NEWEST_FIRST, request, this::row);
    }

    @RequestMapping(value = "/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Block (is_active=false) or unblock a user", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggle(@PathVariable Long pk, RequestData data) {
        User user = users.findById(pk).filter(u -> !u.isStaff()).orElseThrow(ApiException::notFound);
        // Django compares request.data.get('is_active') == False, so only a JSON false says "blocked".
        String message = Boolean.FALSE.equals(data.get("is_active"))
                ? "User blocked successfully." : "User unblocked successfully.";
        FieldErrors e = new FieldErrors();
        Boolean active = e.bool(data, "is_active");
        e.throwIfAny();
        if (active != null) {
            user.setActive(active);
            users.save(user);
        }
        return ApiResponse.admin(200, message, Crud.activeMap(user));
    }

    @GetMapping("/download-csv/")
    @Operation(summary = "Download all app users as users.csv")
    public void downloadCsv(HttpServletResponse response) throws IOException {
        response.setContentType("text/csv");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment; filename=\"users.csv\"");
        List<User> all = users.findAll(notStaff(), Sort.by("id"));
        PrintWriter w = response.getWriter();
        w.write(csvRow("ID", "Full Name", "Email", "Phone Number", "Country Code", "Created At"));
        for (User u : all) {
            w.write(csvRow(String.valueOf(u.getId()), u.getFullName(), u.getEmail(), u.getPhoneNumber(),
                    u.getCountryCode(), Json.pyStr(u.getCreatedAt())));
        }
        w.flush();
    }

    /** Python csv.writer default dialect (QUOTE_MINIMAL, \r\n line endings). */
    private static String csvRow(String... values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            String v = values[i] == null ? "" : values[i];
            if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
                v = "\"" + v.replace("\"", "\"\"") + "\"";
            }
            sb.append(v);
        }
        return sb.append("\r\n").toString();
    }
}
