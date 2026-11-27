package com.yaz.youthconnect.common;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.web.multipart.MultipartFile;

/**
 * Collects DRF-style field validation errors and raises them as one 400
 * response whose message joins every error with a space, the way the Django
 * custom exception handler flattens serializer.errors.
 */
public class FieldErrors {

    public static final String REQUIRED = "This field is required.";
    public static final String BLANK = "This field may not be blank.";
    public static final String NULL = "This field may not be null.";
    public static final String INVALID_EMAIL = "Enter a valid email address.";
    public static final String INVALID_INT = "A valid integer is required.";
    public static final String INVALID_NUMBER = "A valid number is required.";
    public static final String INVALID_DATE =
            "Date has wrong format. Use one of these formats instead: YYYY-MM-DD.";
    public static final String INVALID_IMAGE =
            "Upload a valid image. The file you uploaded was either not an image or a corrupted image.";
    public static final String INVALID_URL = "Enter a valid URL.";

    /** Close to Django's EmailValidator. */
    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*"
                    + "@([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z0-9-]{2,63}$");
    private static final Pattern URL = Pattern.compile("^(https?|ftp)://[^\\s/$.?#].[^\\s]*$", Pattern.CASE_INSENSITIVE);

    private final List<String> errors = new ArrayList<>();

    public FieldErrors add(String message) {
        errors.add(message);
        return this;
    }

    public boolean isEmpty() {
        return errors.isEmpty();
    }

    public void throwIfAny() {
        if (!errors.isEmpty()) {
            throw ApiException.badRequest(String.join(" ", errors));
        }
    }

    /**
     * Validate a CharField. Returns the value (trimmed like DRF), or null when absent.
     *
     * @param required   key must be present (only checked when {@code partial} is false)
     * @param allowBlank empty string allowed
     * @param maxLength  0 = unlimited
     */
    public String string(RequestData data, String key, boolean required, boolean allowBlank, int maxLength,
                         boolean partial) {
        if (!data.has(key) || data.get(key) == null) {
            if (data.has(key) && !allowBlank && !partial) {
                add(NULL);
            } else if (!data.has(key) && required && !partial) {
                add(REQUIRED);
            }
            return null;
        }
        String value = data.getString(key).trim();
        if (value.isEmpty() && !allowBlank) {
            add(BLANK);
            return null;
        }
        if (maxLength > 0 && value.length() > maxLength) {
            add("Ensure this field has no more than " + maxLength + " characters.");
            return null;
        }
        return value;
    }

    public String requiredString(RequestData data, String key, int maxLength) {
        return string(data, key, true, false, maxLength, false);
    }

    public String optionalString(RequestData data, String key, int maxLength) {
        return string(data, key, false, true, maxLength, false);
    }

    public String email(RequestData data, String key, boolean required, boolean allowBlank, boolean partial) {
        String value = string(data, key, required, allowBlank, 254, partial);
        if (value != null && !value.isEmpty() && !EMAIL.matcher(value).matches()) {
            add(INVALID_EMAIL);
            return null;
        }
        return value;
    }

    public String url(RequestData data, String key, boolean required, int maxLength, boolean partial) {
        String value = string(data, key, required, !required, maxLength, partial);
        if (value != null && !value.isEmpty() && !URL.matcher(value).matches()) {
            add(INVALID_URL);
            return null;
        }
        return value;
    }

    public String choice(RequestData data, String key, List<String> choices, boolean required, boolean partial) {
        if (!data.has(key)) {
            if (required && !partial) {
                add(REQUIRED);
            }
            return null;
        }
        String value = data.getString(key);
        if (value == null || !choices.contains(value)) {
            add("\"" + (value == null ? "" : value) + "\" is not a valid choice.");
            return null;
        }
        return value;
    }

    /** Validate an optional image upload; returns the file or null. */
    public MultipartFile image(RequestData data, String key) {
        MultipartFile file = data.getFile(key);
        if (file == null) {
            return null;
        }
        String ct = file.getContentType();
        if (ct == null || !ct.toLowerCase().startsWith("image/")) {
            add(INVALID_IMAGE);
            return null;
        }
        return file;
    }

    public Integer integer(RequestData data, String key, boolean required, boolean partial) {
        if (!data.has(key) || data.isBlankValue(key)) {
            if (required && !partial) {
                add(REQUIRED);
            }
            return null;
        }
        try {
            return data.getInt(key);
        } catch (ApiException e) {
            add(INVALID_INT);
            return null;
        }
    }

    public Long id(RequestData data, String key, boolean required, boolean partial) {
        if (!data.has(key) || data.isBlankValue(key)) {
            if (required && !partial) {
                add(REQUIRED);
            }
            return null;
        }
        try {
            return data.getLong(key);
        } catch (ApiException e) {
            add("Incorrect type. Expected pk value, received str.");
            return null;
        }
    }
}
