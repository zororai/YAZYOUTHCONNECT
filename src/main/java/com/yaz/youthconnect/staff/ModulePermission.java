package com.yaz.youthconnect.staff;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.ModulePermission (table module_permission). */
@Getter
@Setter
@Entity
@Table(name = "module_permission",
        uniqueConstraints = @UniqueConstraint(columnNames = {"staff_member_id", "module_name"}))
public class ModulePermission extends BaseEntity {

    /** MODULE_CHOICES: value -> display name, in the Django order. */
    public static final Map<String, String> MODULES = new LinkedHashMap<>();

    static {
        MODULES.put("user_management", "User Management");
        MODULES.put("helpline_management", "Helpline Management");
        MODULES.put("knowledge_base", "Knowledge Base");
        MODULES.put("quote_management", "Quote Management");
        MODULES.put("quiz_management", "Quiz Management");
        MODULES.put("word_management", "Word Management");
        MODULES.put("faq_management", "FAQ Management");
        MODULES.put("course_management", "Course Management");
        MODULES.put("service_locator", "Service Locator");
        MODULES.put("dial_a_service", "Dial A Service");
        MODULES.put("opportunity_management", "Opportunity Management");
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staff_member_id", nullable = false)
    private StaffMember staffMember;

    @Column(nullable = false, length = 50)
    private String moduleName;

    @Column(nullable = false)
    private boolean canView = false;

    /** "All" permission includes create. */
    @Column(nullable = false)
    private boolean canCreate = false;

    @Column(nullable = false)
    private boolean canUpdate = false;

    @Column(nullable = false)
    private boolean canDelete = false;

    public String getModuleDisplayName() {
        return MODULES.getOrDefault(moduleName, moduleName);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("module_name", moduleName);
        m.put("module_display_name", getModuleDisplayName());
        m.put("can_view", canView);
        m.put("can_create", canCreate);
        m.put("can_update", canUpdate);
        m.put("can_delete", canDelete);
        return m;
    }
}
