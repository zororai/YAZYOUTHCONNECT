package com.yaz.youthconnect.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;

/**
 * Port of utils/pagination.py (CustomPagination): ?page=N&amp;page_size=M,
 * default 10 per page, max 50, and the same response layout:
 *
 * <pre>
 * {"success": true, "message": "Paginated results", "status_code": 200,
 *  "data": {"total_items", "page_size", "current_page", "total_pages", "records"}}
 * </pre>
 */
public final class Pagination {

    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 50;

    private Pagination() {
    }

    public static int pageSize(HttpServletRequest request) {
        String raw = request.getParameter("page_size");
        if (raw != null) {
            try {
                int size = Integer.parseInt(raw.trim());
                if (size > 0) {
                    return Math.min(size, MAX_PAGE_SIZE);
                }
            } catch (NumberFormatException ignored) {
                // DRF falls back to the default page size
            }
        }
        return DEFAULT_PAGE_SIZE;
    }

    /** 1-based page number; DRF raises NotFound("Invalid page.") for garbage. */
    public static int pageNumber(HttpServletRequest request) {
        String raw = request.getParameter("page");
        if (raw == null || raw.isBlank() || raw.equals("last")) {
            return 1;
        }
        try {
            int page = Integer.parseInt(raw.trim());
            if (page < 1) {
                throw ApiException.notFound("Invalid page.");
            }
            return page;
        } catch (NumberFormatException e) {
            throw ApiException.notFound("Invalid page.");
        }
    }

    public static Pageable pageable(HttpServletRequest request, Sort sort) {
        return PageRequest.of(pageNumber(request) - 1, pageSize(request), sort);
    }

    public static Pageable pageable(HttpServletRequest request) {
        return pageable(request, Sort.unsorted());
    }

    /** Paginate an in-memory list (for querysets Django filtered in Python). */
    public static <T> Page<T> paginate(List<T> all, HttpServletRequest request) {
        Pageable pageable = pageable(request);
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    public static <T> ResponseEntity<Object> response(Page<T> page, Function<T, ?> mapper) {
        List<?> records = page.getContent().stream().map(mapper).toList();
        return response(page, records);
    }

    public static ResponseEntity<Object> response(Page<?> page, List<?> records) {
        int totalPages = Math.max(1, page.getTotalPages());
        int current = page.getNumber() + 1;
        if (current > totalPages) {
            throw ApiException.notFound("Invalid page.");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if (records.isEmpty()) {
            data.put("total_items", 0);
            data.put("page_size", 0);
            data.put("current_page", 0);
            data.put("total_pages", 0);
            data.put("records", List.of());
            return ApiResponse.success(200).message("Paginated results").data(data).build(204);
        }
        data.put("total_items", page.getTotalElements());
        data.put("page_size", page.getSize());
        data.put("current_page", current);
        data.put("total_pages", totalPages);
        data.put("records", records);
        return ApiResponse.success(200).message("Paginated results").data(data).build(200);
    }
}
