package com.yaz.youthconnect.staff;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Cascade;
import com.yaz.youthconnect.common.Crud;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.CurrentUser;
import com.yaz.youthconnect.security.SuperuserOnly;
import com.yaz.youthconnect.users.User;
import com.yaz.youthconnect.users.UserRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Staff accounts and their module permissions (superuser only), plus a staff member's own permissions. */
@RestController
@RequestMapping("/api/v1/admin/staff")
@Tag(name = "Admin - Staff")
public class AdminStaffController {

    /** Every table with a user foreign key, cleared before the user row (Django on_delete=CASCADE). */
    static final String[] USER_CASCADE = {
            "delete from ModulePermission p where p.staffMember.id in (select s.id from StaffMember s where s.user.id = :id)",
            "delete from StaffMember s where s.user.id = :id",
            "delete from ChatMessage m where m.chat.id in (select c.id from Chat c where c.user.id = :id)",
            "delete from Chat c where c.user.id = :id",
            "delete from UserDeviceToken t where t.user.id = :id",
            "delete from MedicationNotification n where n.user.id = :id",
            "delete from MedicationReminder r where r.user.id = :id",
            "delete from UserQuizQuestionHistory h where h.user.id = :id",
            "delete from UserQuizAttempt a where a.user.id = :id",
            "delete from UserModuleProgress p where p.user.id = :id",
            "delete from UserCourseProgress p where p.user.id = :id",
            "delete from CourseCertificate c where c.user.id = :id",
            "delete from JobBookmark b where b.user.id = :id",
            "delete from QuoteBookmark b where b.user.id = :id",
            "delete from QuoteLike l where l.user.id = :id",
            "delete from KnowledgeBaseTopicLike l where l.user.id = :id",
            "delete from UserScore s where s.user.id = :id",
            "delete from DialAService d where d.user.id = :id",
            "delete from User u where u.id = :id"};

    record PermissionBody(@Schema(allowableValues = {"user_management", "helpline_management", "knowledge_base",
            "quote_management", "quiz_management", "word_management", "faq_management", "course_management",
            "service_locator", "dial_a_service", "opportunity_management"}) String module_name,
                          Boolean can_view, Boolean can_create, Boolean can_update, Boolean can_delete) {
    }

    record CreateBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String role_title,
                      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
                      @Schema(minLength = 6, requiredMode = Schema.RequiredMode.REQUIRED) String password,
                      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<PermissionBody> permissions) {
    }

    record UpdateBody(String role_title, String email, @Schema(minLength = 6) String password, Boolean is_active,
                      @Schema(description = "Replaces all permissions") List<PermissionBody> permissions) {
    }

    record ToggleBody(Boolean is_active) {
    }

    private final StaffMemberRepository staff;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Cascade cascade;

    public AdminStaffController(StaffMemberRepository staff, UserRepository users, PasswordEncoder encoder,
                                Cascade cascade) {
        this.staff = staff;
        this.users = users;
        this.encoder = encoder;
        this.cascade = cascade;
    }

    private static Map<String, Object> row(StaffMember s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("email", s.getUser().getEmail());
        m.put("full_name", s.getUser().getFullName());
        m.put("role_title", s.getRoleTitle());
        m.put("is_active", s.isActive());
        m.put("created_at", Json.dt(s.getCreatedAt()));
        return m;
    }

    /** StaffMemberDetailSerializer. */
    private static Map<String, Object> detail(StaffMember s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("email", s.getUser().getEmail());
        m.put("full_name", s.getUser().getFullName());
        m.put("role_title", s.getRoleTitle());
        m.put("is_active", s.isActive());
        m.put("permissions", s.getPermissions().stream().map(p -> {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("id", p.getId());
            pm.put("module_name", p.getModuleName());
            pm.put("can_view", p.isCanView());
            pm.put("can_create", p.isCanCreate());
            pm.put("can_update", p.isCanUpdate());
            pm.put("can_delete", p.isCanDelete());
            return pm;
        }).toList());
        m.put("created_at", Json.dt(s.getCreatedAt()));
        return m;
    }

    @SuperuserOnly
    @GetMapping("/")
    @Operation(summary = "List staff (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> list(HttpServletRequest request) {
        return Crud.page(staff, Specs.<StaffMember>bool(request, "is_active", "isActive")
                        .and(Specs.search(request, "user.email", "user.fullName", "roleTitle")),
                Crud.NEWEST_FIRST, request, AdminStaffController::row);
    }

    @SuperuserOnly
    @PostMapping("/")
    @Transactional
    @Operation(summary = "Create a staff login with module permissions", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = CreateBody.class))))
    public ResponseEntity<Object> create(RequestData data) {
        FieldErrors e = new FieldErrors();
        String role = e.requiredString(data, "role_title", 255);
        String email = e.email(data, "email", true, false, false);
        if (email != null && users.existsByEmail(email)) {
            e.add("A user with this email already exists.");
        }
        String password = password(data, e, true);
        List<Map<String, Object>> permissions = permissions(data, e, true);
        e.throwIfAny();

        User user = new User();
        user.setEmail(email);
        user.setFullName(email.split("@")[0]);
        user.setStaff(true);
        user.setVerified(true);
        user.setActive(true);
        user.setPassword(encoder.encode(password));
        users.save(user);

        StaffMember member = new StaffMember();
        member.setUser(user);
        member.setRoleTitle(role);
        setPermissions(member, permissions);
        staff.save(member);
        return ApiResponse.admin(201, "Staff member created successfully.", detail(member));
    }

    @SuperuserOnly
    @GetMapping("/{pk}/")
    @Operation(summary = "Staff member with permissions")
    public ResponseEntity<Object> get(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Staff member retrieved successfully.", detail(Crud.get(staff, pk)));
    }

    @SuperuserOnly
    @RequestMapping(value = "/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Transactional
    @Operation(summary = "Update role, email, password, status and/or permissions (always partial)",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = UpdateBody.class))))
    public ResponseEntity<Object> update(@PathVariable Long pk, RequestData data) {
        StaffMember member = Crud.get(staff, pk);
        User user = member.getUser();
        FieldErrors e = new FieldErrors();
        String role = e.string(data, "role_title", false, false, 255, true);
        String email = e.email(data, "email", false, false, true);
        if (email != null && !email.equals(user.getEmail()) && users.existsByEmail(email)) {
            e.add("A user with this email already exists.");
        }
        String password = password(data, e, false);
        Boolean active = e.bool(data, "is_active");
        List<Map<String, Object>> permissions = data.has("permissions") ? permissions(data, e, false) : null;
        e.throwIfAny();

        if (role != null) {
            member.setRoleTitle(role);
        }
        if (email != null) {
            user.setEmail(email);
            if (user.getFullName() != null && user.getFullName().contains("@")) {
                user.setFullName(email.split("@")[0]);
            }
        }
        if (password != null) {
            user.setPassword(encoder.encode(password));
        }
        if (active != null) {
            member.setActive(active);
            user.setActive(active);
        }
        users.save(user);
        if (permissions != null) {
            member.getPermissions().clear();
            staff.saveAndFlush(member);
            setPermissions(member, permissions);
        }
        staff.save(member);
        return ApiResponse.admin(200, "Staff member updated successfully.", detail(member));
    }

    @SuperuserOnly
    @DeleteMapping("/{pk}/")
    @Operation(summary = "Delete a staff member and their user account")
    public ResponseEntity<Object> delete(@PathVariable Long pk) {
        StaffMember member = Crud.get(staff, pk);
        cascade.delete(member.getUser().getId(), USER_CASCADE);
        return ApiResponse.admin(200, "Staff member deleted successfully.");
    }

    @SuperuserOnly
    @RequestMapping(value = "/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Transactional
    @Operation(summary = "Activate / deactivate a staff member (also their login)",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggle(@PathVariable Long pk, RequestData data) {
        StaffMember member = Crud.get(staff, pk);
        String message = Boolean.FALSE.equals(data.get("is_active"))
                ? "Staff member deactivated successfully." : "Staff member activated successfully.";
        FieldErrors e = new FieldErrors();
        Boolean active = e.bool(data, "is_active");
        e.throwIfAny();
        if (active != null) {
            member.setActive(active);
        }
        member.getUser().setActive(member.isActive());
        users.save(member.getUser());
        staff.save(member);
        return ApiResponse.admin(200, message, Crud.activeMap(member));
    }

    @GetMapping("/permissions/")
    @Operation(summary = "The logged-in staff member's own permissions")
    public ResponseEntity<Object> myPermissions() {
        User user = CurrentUser.get();
        if (!user.isStaff()) {
            return ApiResponse.error(403, "You are not authorized to access staff permissions.");
        }
        Optional<StaffMember> member = staff.findByUserId(user.getId());
        if (member.isEmpty()) {
            return ApiResponse.error(404, "Staff profile not found.");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("staff_id", member.get().getId());
        data.put("role_title", member.get().getRoleTitle());
        data.put("permissions", member.get().getPermissions().stream().map(ModulePermission::toMap).toList());
        return ApiResponse.ok("Staff permissions fetched successfully.", data);
    }

    // ------------------------------------------------------------ helpers

    private static String password(RequestData data, FieldErrors e, boolean required) {
        if (!data.has("password")) {
            if (required) {
                e.add(FieldErrors.REQUIRED);
            }
            return null;
        }
        String p = data.getString("password");
        if (p == null || p.isEmpty()) {
            e.add(FieldErrors.BLANK);
            return null;
        }
        if (p.length() < 6) {
            e.add("Ensure this field has at least 6 characters.");
            return null;
        }
        return p;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> permissions(RequestData data, FieldErrors e, boolean create) {
        Object raw = data.get("permissions");
        if (!data.has("permissions")) {
            e.add(FieldErrors.REQUIRED);
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            e.add("Expected a list of items but got type \"str\".");
            return List.of();
        }
        if (create && list.isEmpty()) {
            e.add("At least one module permission must be provided.");
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                e.add("Expected a dictionary of items but got type \"str\".");
                return List.of();
            }
            if (!m.containsKey("module_name")) {
                e.add("Each permission must have a 'module_name' field.");
                return List.of();
            }
            if (!ModulePermission.MODULES.containsKey(String.valueOf(m.get("module_name")))) {
                e.add("Invalid module name: " + m.get("module_name"));
                return List.of();
            }
            result.add((Map<String, Object>) m);
        }
        return result;
    }

    private static void setPermissions(StaffMember member, List<Map<String, Object>> permissions) {
        for (Map<String, Object> p : permissions) {
            ModulePermission mp = new ModulePermission();
            mp.setStaffMember(member);
            mp.setModuleName(String.valueOf(p.get("module_name")));
            mp.setCanView(flag(p.get("can_view")));
            mp.setCanCreate(flag(p.get("can_create")));
            mp.setCanUpdate(flag(p.get("can_update")));
            mp.setCanDelete(flag(p.get("can_delete")));
            member.getPermissions().add(mp);
        }
    }

    /** Boolean permission flag; missing = false. */
    private static boolean flag(Object v) {
        return v != null && RequestData.coerceBool(v);
    }
}
