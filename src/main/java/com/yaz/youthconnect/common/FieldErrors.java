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

    /** DRF BooleanField: returns null when absent; "Must be a valid boolean." on garbage. */
    public Boolean bool(RequestData data, String key) {
        if (!data.has(key)) {
            return null;
        }
        Object v = data.get(key);
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n && (n.intValue() == 0 || n.intValue() == 1)) {
            return n.intValue() == 1;
        }
        if (v instanceof String s) {
            switch (s.trim()) {
                case "true", "True", "TRUE", "t", "T", "1", "yes", "Yes", "YES", "y", "Y", "on", "On", "ON":
                    return true;
                case "false", "False", "FALSE", "f", "F", "0", "no", "No", "NO", "n", "N", "off", "Off", "OFF", "":
                    return false;
                default:
                    break;
            }
        }
        add("Must be a valid boolean.");
        return null;
    }

    /**
     * DRF PrimaryKeyRelatedField. Returns the entity, or null when absent / allowed null.
     */
    public <E> E fk(RequestData data, String key, org.springframework.data.jpa.repository.JpaRepository<E, Long> repo,
                    boolean required, boolean allowNull, boolean partial) {
        if (!data.has(key)) {
            if (required && !partial) {
                add(REQUIRED);
            }
            return null;
        }
        Object raw = data.get(key);
        if (raw == null || (raw instanceof String s && s.isEmpty())) {
            if (!allowNull) {
                add(raw == null ? NULL : REQUIRED);
            }
            return null;
        }
        long id;
        try {
            id = raw instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            add("Incorrect type. Expected pk value, received str.");
            return null;
        }
        java.util.Optional<E> found = repo.findById(id);
        if (found.isEmpty()) {
            add("Invalid pk \"" + id + "\" - object does not exist.");
            return null;
        }
        return found.get();
    }

    /**
     * DRF DecimalField(max_digits, decimal_places), optional and nullable.
     *
     * @return the value; {@code null} when absent, blank or invalid (check {@code data.has(key)} to clear)
     */
    public java.math.BigDecimal decimal(RequestData data, String key, int maxDigits, int decimalPlaces,
                                        boolean required, boolean partial) {
        if (!data.has(key) || data.isBlankValue(key)) {
            if (!data.has(key) && required && !partial) {
                add(REQUIRED);
            }
            return null;
        }
        java.math.BigDecimal value;
        try {
            value = new java.math.BigDecimal(data.getString(key).trim());
        } catch (NumberFormatException e) {
            add(INVALID_NUMBER);
            return null;
        }
        // DRF DecimalField.validate_precision, on the value as written
        int exponent = -value.scale();
        int len = value.unscaledValue().abs().toString().length();
        int digits;
        int whole;
        int scale;
        if (exponent >= 0) {
            digits = len + exponent;
            whole = digits;
            scale = 0;
        } else if (len > -exponent) {
            digits = len;
            whole = digits + exponent;
            scale = -exponent;
        } else {
            digits = -exponent;
            whole = 0;
            scale = digits;
        }
        if (digits > maxDigits) {
            add("Ensure that there are no more than " + maxDigits + " digits in total.");
            return null;
        }
        if (scale > decimalPlaces) {
            add("Ensure that there are no more than " + decimalPlaces + " decimal places.");
            return null;
        }
        if (whole > maxDigits - decimalPlaces) {
            add("Ensure that there are no more than " + (maxDigits - decimalPlaces) + " digits before the decimal point.");
            return null;
        }
        return value;
    }

    /** DRF DateField (YYYY-MM-DD). */
    public java.time.LocalDate date(RequestData data, String key, boolean required, boolean allowNull,
                                    boolean partial) {
        if (!data.has(key)) {
            if (required && !partial) {
                add(REQUIRED);
            }
            return null;
        }
        if (data.isBlankValue(key)) {
            if (!allowNull) {
                add(data.get(key) == null ? NULL : INVALID_DATE);
            }
            return null;
        }
        try {
            return java.time.LocalDate.parse(data.getString(key).trim());
        } catch (java.time.format.DateTimeParseException e) {
            add(INVALID_DATE);
            return null;
        }
    }

    /**
     * DRF JSONField: JSON bodies pass the value through; form-data strings are parsed as JSON.
     *
     * @return the parsed value, or {@code fallback} when absent
     */
    public Object json(RequestData data, String key, Object fallback, tools.jackson.databind.ObjectMapper mapper) {
        if (!data.has(key)) {
            return fallback;
        }
        Object raw = data.get(key);
        if (raw instanceof String s && !data.isJson()) {
            try {
                return mapper.readValue(s, Object.class);
            } catch (Exception e) {
                add("Value must be valid JSON.");
                return fallback;
            }
        }
        return raw;
    }

    /** DRF TimeField accepting HH:MM or HH:MM:SS. */
    public java.time.LocalTime time(RequestData data, String key, boolean required) {
        if (!data.has(key) || data.get(key) == null) {
            if (required) {
                add(REQUIRED);
            }
            return null;
        }
        String raw = data.getString(key).trim();
        try {
            if (raw.matches("\\d{1,2}:\\d{2}")) {
                return java.time.LocalTime.parse(raw.length() == 4 ? "0" + raw : raw);
            }
            if (raw.matches("\\d{1,2}:\\d{2}:\\d{2}")) {
                return java.time.LocalTime.parse(raw.length() == 7 ? "0" + raw : raw);
            }
        } catch (java.time.format.DateTimeParseException ignored) {
            // falls through to the error below
        }
        add("Time has wrong format. Use one of these formats instead: hh:mm, hh:mm:ss.");
        return null;
    }

    /** Result of {@link #imageUpdate}: whether to change the image, and the new file (null = clear). */
    public record ImageUpdate(boolean change, MultipartFile file) {
        public static final ImageUpdate NONE = new ImageUpdate(false, null);
    }

    /** Optional ImageField on update: a file replaces it, an explicit blank / null clears it. */
    public ImageUpdate imageUpdate(RequestData data, String key) {
        MultipartFile file = image(data, key);
        if (file != null) {
            return new ImageUpdate(true, file);
        }
        if (data.has(key) && !data.hasFile(key)) {
            Object raw = data.get(key);
            if (raw == null || (raw instanceof String s && (s.isEmpty() || s.equals("null")))) {
                return new ImageUpdate(true, null);
            }
            add("The submitted data was not a file. Check the encoding type on the form.");
        }
        return ImageUpdate.NONE;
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
