package com.yaz.youthconnect.security;

import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.yaz.youthconnect.common.ApiException;
import com.yaz.youthconnect.staff.ModulePermission;
import com.yaz.youthconnect.staff.StaffMember;
import com.yaz.youthconnect.staff.StaffMemberRepository;
import com.yaz.youthconnect.users.User;

/**
 * Enforces {@link AdminModule} and {@link SuperuserOnly} before the controller
 * runs, like DRF checks permission_classes before the view body.
 */
@Component
public class AdminAccessInterceptor implements HandlerInterceptor {

    private static final String DENIED = "You do not have permission to perform this action.";

    private final StaffMemberRepository staffMembers;

    public AdminAccessInterceptor(StaffMemberRepository staffMembers) {
        this.staffMembers = staffMembers;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod hm)) {
            return true;
        }
        SuperuserOnly superOnly = find(hm, SuperuserOnly.class);
        AdminModule module = find(hm, AdminModule.class);
        if (superOnly == null && module == null) {
            return true;
        }
        if ("OPTIONS".equals(request.getMethod())) {
            return true;
        }

        User user = CurrentUser.get(); // 401 when anonymous
        if (user.isSuperuser()) {
            return true;
        }
        if (superOnly != null || !user.isStaff()) {
            throw ApiException.forbidden(DENIED);
        }

        Optional<StaffMember> staff = staffMembers.findByUserId(user.getId());
        if (staff.isEmpty() || !staff.get().isActive()) {
            throw ApiException.forbidden(DENIED);
        }
        ModulePermission permission = staff.get().getPermissions().stream()
                .filter(p -> module.value().equals(p.getModuleName()))
                .findFirst()
                .orElseThrow(() -> ApiException.forbidden(DENIED));

        boolean allowed = switch (request.getMethod()) {
            case "GET", "HEAD" -> permission.isCanView();
            case "POST" -> permission.isCanCreate();
            case "PUT", "PATCH" -> permission.isCanUpdate();
            case "DELETE" -> permission.isCanDelete();
            default -> false;
        };
        if (!allowed) {
            throw ApiException.forbidden(DENIED);
        }
        return true;
    }

    private static <A extends java.lang.annotation.Annotation> A find(HandlerMethod hm, Class<A> type) {
        A onMethod = AnnotatedElementUtils.findMergedAnnotation(hm.getMethod(), type);
        return onMethod != null ? onMethod : AnnotatedElementUtils.findMergedAnnotation(hm.getBeanType(), type);
    }
}
