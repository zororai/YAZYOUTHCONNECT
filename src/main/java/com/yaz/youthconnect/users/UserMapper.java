package com.yaz.youthconnect.users;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.staff.ModulePermission;
import com.yaz.youthconnect.staff.StaffMemberRepository;

/** Ports of UserProfileSerializer and AdminProfileSerializer. */
@Component
public class UserMapper {

    private final MediaStorage media;
    private final StaffMemberRepository staffMembers;

    public UserMapper(MediaStorage media, StaffMemberRepository staffMembers) {
        this.media = media;
        this.staffMembers = staffMembers;
    }

    /** UserProfileSerializer (used without request context, so image URLs are relative). */
    public Map<String, Object> profile(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("full_name", u.getFullName());
        m.put("email", u.getEmail());
        m.put("country_code", u.getCountryCode());
        m.put("phone_number", u.getPhoneNumber());
        m.put("profile_image", media.relativeUrl(u.getProfileImage()));
        m.put("is_verified", u.isVerified());
        return m;
    }

    /** AdminProfileSerializer. */
    @Transactional(readOnly = true)
    public Map<String, Object> adminProfile(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("full_name", u.getFullName());
        m.put("email", u.getEmail());
        m.put("country_code", u.getCountryCode());
        m.put("phone_number", u.getPhoneNumber());
        m.put("profile_image", media.relativeUrl(u.getProfileImage()));
        m.put("user_type", u.isSuperuser() ? "superuser" : u.isStaff() ? "staff" : "user");
        m.put("is_superuser", u.isSuperuser());
        m.put("is_staff", u.isStaff());
        m.put("permissions", permissions(u));
        return m;
    }

    /** "all" for superusers, a list for staff, null otherwise. */
    public Object permissions(User u) {
        if (u.isSuperuser()) {
            return "all";
        }
        if (u.isStaff()) {
            return staffMembers.findByUserId(u.getId())
                    .map(s -> s.getPermissions().stream().map(ModulePermission::toMap).toList())
                    .orElse(List.of());
        }
        return null;
    }
}
