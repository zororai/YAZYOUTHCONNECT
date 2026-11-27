package com.yaz.youthconnect.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.http.ResponseEntity;

/**
 * Behaviour of DRF's generic views (ListCreateAPIView, RetrieveUpdateDestroyAPIView,
 * UpdateAPIView) as reusable helpers.
 */
public final class Crud {

    public static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private Crud() {
    }

    /** get_object(): 404 {"message": "Not found."}. */
    public static <E> E get(JpaRepository<E, Long> repo, Long id) {
        return repo.findById(id).orElseThrow(ApiException::notFound);
    }

    /** Paginated list with CustomPagination's envelope. */
    public static <E> ResponseEntity<Object> page(JpaSpecificationExecutor<E> repo, Specification<E> spec, Sort sort,
                                                  HttpServletRequest request, Function<E, ?> mapper) {
        Page<E> page = repo.findAll(spec, Pagination.pageable(request, sort));
        return Pagination.response(page, mapper);
    }

    /**
     * A view that wraps the paginated response inside another envelope, e.g.
     * {"success": true, "message": "Service locators retrieved successfully.", "data": {paginated}}.
     */
    public static <E> ResponseEntity<Object> wrappedPage(JpaSpecificationExecutor<E> repo, Specification<E> spec,
                                                         Sort sort, HttpServletRequest request,
                                                         Function<E, ?> mapper, String message) {
        ResponseEntity<Object> inner = page(repo, spec, sort, request, mapper);
        return ApiResponse.admin(200, message, inner.getBody());
    }

    /** Unpaginated list. */
    public static <E> List<Object> list(JpaSpecificationExecutor<E> repo, Specification<E> spec, Sort sort,
                                        Function<E, ?> mapper) {
        return repo.findAll(spec, sort).stream().<Object>map(mapper).toList();
    }

    /**
     * UpdateAPIView with an {id, is_active} serializer (PUT or PATCH).
     * Returns {"success": true, "message": ..., "data": {"id", "is_active"}}.
     */
    public static <E extends Activatable> ResponseEntity<Object> toggle(JpaRepository<E, Long> repo, Long id,
                                                                       RequestData data, String message) {
        E entity = get(repo, id);
        FieldErrors errors = new FieldErrors();
        Boolean active = errors.bool(data, "is_active");
        errors.throwIfAny();
        if (active != null) {
            entity.setActive(active);
            repo.save(entity);
        }
        return ApiResponse.admin(200, message, activeMap(entity));
    }

    public static Map<String, Object> activeMap(Activatable entity) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", entity.getId());
        m.put("is_active", entity.isActive());
        return m;
    }

    /** True for PATCH (partial update), false for PUT. */
    public static boolean isPartial(HttpServletRequest request) {
        return "PATCH".equalsIgnoreCase(request.getMethod());
    }
}
