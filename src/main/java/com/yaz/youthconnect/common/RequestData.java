package com.yaz.youthconnect.common;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.web.multipart.MultipartFile;

/**
 * Equivalent of DRF's {@code request.data}: the parsed body of a JSON,
 * multipart or url-encoded request, plus uploaded files.
 *
 * <p>The Django API accepts JSON and form-data on the same endpoint (the admin
 * panel uploads images with multipart, the mobile app sends JSON), so
 * controllers take a {@code RequestData} parameter instead of a fixed DTO.
 */
public class RequestData {

    private final Map<String, Object> values;
    private final Map<String, List<String>> multiValues;
    private final Map<String, MultipartFile> files;
    private boolean json;

    public RequestData(Map<String, Object> values, Map<String, List<String>> multiValues,
                       Map<String, MultipartFile> files) {
        this.values = values == null ? new LinkedHashMap<>() : values;
        this.multiValues = multiValues == null ? Collections.emptyMap() : multiValues;
        this.files = files == null ? Collections.emptyMap() : files;
    }

    public static RequestData empty() {
        return new RequestData(new LinkedHashMap<>(), null, null);
    }

    /** Data that came from a JSON body (values keep their JSON types). */
    public static RequestData of(Map<String, Object> values) {
        RequestData d = new RequestData(new LinkedHashMap<>(values), null, null);
        d.json = true;
        return d;
    }

    /** True when the body was JSON (not multipart / url-encoded form data). */
    public boolean isJson() {
        return json;
    }

    /** {@code key in request.data} */
    public boolean has(String key) {
        return values.containsKey(key) || files.containsKey(key);
    }

    public Set<String> keys() {
        return values.keySet();
    }

    public Map<String, Object> asMap() {
        return values;
    }

    public Object get(String key) {
        if (values.containsKey(key)) {
            return values.get(key);
        }
        return files.get(key);
    }

    /** Python truthiness: {@code not request.data.get(key)}. */
    public boolean isBlank(String key) {
        Object v = get(key);
        if (v == null) {
            return true;
        }
        if (v instanceof String s) {
            return s.isEmpty();
        }
        if (v instanceof Boolean b) {
            return !b;
        }
        if (v instanceof Number n) {
            return n.doubleValue() == 0;
        }
        if (v instanceof Collection<?> c) {
            return c.isEmpty();
        }
        if (v instanceof Map<?, ?> m) {
            return m.isEmpty();
        }
        if (v instanceof MultipartFile f) {
            return f.isEmpty();
        }
        return false;
    }

    /** Present but null or an empty/whitespace string. */
    public boolean isBlankValue(String key) {
        Object v = values.get(key);
        return v == null || (v instanceof String s && s.isBlank());
    }

    public String getString(String key) {
        Object v = values.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof String s) {
            return s;
        }
        return String.valueOf(v);
    }

    /** Trimmed string, or {@code null} if missing/blank. */
    public String getTrimmed(String key) {
        String s = getString(key);
        if (s == null) {
            return null;
        }
        s = s.trim();
        return s.isEmpty() ? null : s;
    }

    public String getString(String key, String defaultValue) {
        String v = getString(key);
        return v == null ? defaultValue : v;
    }

    public Integer getInt(String key) {
        Object v = values.get(key);
        if (v == null || (v instanceof String s && s.isBlank())) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("A valid integer is required.");
        }
    }

    public Long getLong(String key) {
        Object v = values.get(key);
        if (v == null || (v instanceof String s && s.isBlank())) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("A valid integer is required.");
        }
    }

    public BigDecimal getDecimal(String key) {
        Object v = values.get(key);
        if (v == null || (v instanceof String s && s.isBlank())) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("A valid number is required.");
        }
    }

    /** DRF BooleanField coercion: true/"true"/"1"/"yes"/"on". */
    public Boolean getBool(String key) {
        Object v = values.get(key);
        if (v == null) {
            return null;
        }
        return coerceBool(v);
    }

    public boolean getBool(String key, boolean defaultValue) {
        Boolean b = getBool(key);
        return b == null ? defaultValue : b;
    }

    public static boolean coerceBool(Object v) {
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n) {
            return n.intValue() != 0;
        }
        String s = String.valueOf(v).trim().toLowerCase();
        return s.equals("1") || s.equals("true") || s.equals("yes") || s.equals("on") || s.equals("t") || s.equals("y");
    }

    /** {@code request.data.getlist(key)} for form data, or a JSON array. */
    @SuppressWarnings("unchecked")
    public List<Object> getList(String key) {
        Object v = values.get(key);
        if (v instanceof List<?> l) {
            return (List<Object>) l;
        }
        List<String> mv = multiValues.get(key);
        if (mv != null) {
            return new ArrayList<>(mv);
        }
        if (v == null) {
            return new ArrayList<>();
        }
        List<Object> single = new ArrayList<>();
        single.add(v);
        return single;
    }

    public MultipartFile getFile(String key) {
        MultipartFile f = files.get(key);
        return (f == null || f.isEmpty()) ? null : f;
    }

    public boolean hasFile(String key) {
        return getFile(key) != null;
    }

    public void put(String key, Object value) {
        values.put(key, value);
    }
}
