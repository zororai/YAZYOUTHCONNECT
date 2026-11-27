package com.yaz.youthconnect.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Port of {@code permission_classes = [IsAuthenticated, IsAdminUser]} (is_superuser only). */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface SuperuserOnly {
}
