package com.yaz.youthconnect.common;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.domain.Specification;

/**
 * Query building blocks that reproduce DRF's SearchFilter, django-filter's
 * filterset_fields, and the start_date / end_date filters used by the views.
 */
public final class Specs {

    private Specs() {
    }

    public static <E> Specification<E> all() {
        return (root, query, cb) -> cb.conjunction();
    }

    /**
     * DRF SearchFilter: {@code ?search=a b} - every term must match at least one
     * field (case-insensitive contains). Fields may traverse relations, e.g. "province.name".
     */
    public static <E> Specification<E> search(HttpServletRequest request, String... fields) {
        String raw = request.getParameter("search");
        if (raw == null || raw.isBlank()) {
            return all();
        }
        String[] terms = raw.replace('\u0000', ' ').replace(',', ' ').trim().split("\\s+");
        return (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            for (String term : terms) {
                String like = "%" + term.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                List<Predicate> or = new ArrayList<>();
                for (String field : fields) {
                    Expression<String> path = path(root, field).as(String.class);
                    or.add(cb.like(cb.lower(path), like, '\\'));
                }
                and.add(cb.or(or.toArray(Predicate[]::new)));
            }
            query.distinct(true);
            return cb.and(and.toArray(Predicate[]::new));
        };
    }

    /** django-filter BooleanFilter: true/True/1 and false/False/0; anything else = no filter. */
    public static <E> Specification<E> bool(HttpServletRequest request, String param, String attribute) {
        String raw = request.getParameter(param);
        Boolean value = parseBool(raw);
        if (value == null) {
            return all();
        }
        return (root, query, cb) -> cb.equal(root.get(attribute), value);
    }

    public static Boolean parseBool(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw) {
            case "true", "True", "1" -> Boolean.TRUE;
            case "false", "False", "0" -> Boolean.FALSE;
            default -> null;
        };
    }

    /**
     * django-filter ModelChoiceFilter on a foreign key: {@code ?province=3}.
     * {@code exists} checks the id; an unknown id is a 400 like django-filter.
     */
    public static <E> Specification<E> fk(HttpServletRequest request, String param, String relation,
                                          java.util.function.LongPredicate exists) {
        String raw = request.getParameter(param);
        if (raw == null || raw.isEmpty()) {
            return all();
        }
        long id;
        try {
            id = Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Select a valid choice. That choice is not one of the available choices.");
        }
        if (!exists.test(id)) {
            throw ApiException.badRequest("Select a valid choice. That choice is not one of the available choices.");
        }
        return (root, query, cb) -> cb.equal(root.get(relation).get("id"), id);
    }

    /** created_at__date__gte=start_date and created_at__date__lte=end_date (YYYY-MM-DD). */
    public static <E> Specification<E> createdBetween(HttpServletRequest request) {
        LocalDate start = parseDate(request.getParameter("start_date"));
        LocalDate end = parseDate(request.getParameter("end_date"));
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (start != null) {
                ps.add(cb.greaterThanOrEqualTo(root.get("createdAt"), start.atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            if (end != null) {
                ps.add(cb.lessThan(root.get("createdAt"), end.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest("Invalid date format. Use 'YYYY-MM-DD'.");
        }
    }

    private static Path<?> path(From<?, ?> root, String dotted) {
        String[] parts = dotted.split("\\.");
        From<?, ?> from = root;
        for (int i = 0; i < parts.length - 1; i++) {
            from = from.join(parts[i], jakarta.persistence.criteria.JoinType.LEFT);
        }
        return from.get(parts[parts.length - 1]);
    }
}
