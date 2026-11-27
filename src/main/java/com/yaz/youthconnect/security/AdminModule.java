package com.yaz.youthconnect.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Port of {@code permission_classes = [IsAuthenticated, IsAdminOrHasModuleAccess]}
 * with {@code module_name = "..."}. Superusers always pass; active staff need the
 * module permission matching the HTTP method (GET=view, POST=create,
 * PUT/PATCH=update, DELETE=delete).
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminModule {

    /** ModulePermission.module_name, e.g. "knowledge_base". */
    String value();
}
