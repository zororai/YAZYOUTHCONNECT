package com.yaz.youthconnect.common;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Java port of utils/validators.py. Messages are identical to the Django ones
 * so the mobile app and admin panel keep showing the same text.
 */
public final class Validators {

    private static final Pattern EMAIL = Pattern.compile("(^[a-z0-9]+[\\._]?[a-z0-9]+[@]\\w+[.]\\w{2,3}$)");
    private static final Pattern PHONE = Pattern.compile("^\\+?[1-9]\\d{1,14}$");

    private Validators() {
    }

    /** "full_name" -> "Full Name" (Python's str.replace('_',' ').title()). */
    public static String titleCase(String field) {
        return Arrays.stream(field.replace('_', ' ').split(" ", -1))
                .map(w -> w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }

    /** validate_blank_fields: raises on the first field that is missing or blank. */
    public static void validateBlankFields(RequestData data, String... fields) {
        for (String field : fields) {
            if (data.isBlank(field)) {
                throw ApiException.badRequest(
                        "The '" + titleCase(field) + "' fields are required and cannot be blank.");
            }
        }
    }

    public static void validateRequiredFields(RequestData data, String... fields) {
        List<String> missing = Arrays.stream(fields).filter(f -> !data.has(f)).toList();
        if (!missing.isEmpty()) {
            throw ApiException.badRequest("Missing required fields: " + String.join(", ", missing));
        }
    }

    public static void validateEmailFormat(RequestData data, String field) {
        String email = data.getString(field);
        if (email != null && !email.isEmpty() && !EMAIL.matcher(email).find()) {
            throw ApiException.badRequest("Invalid email format. Please enter a valid email address.");
        }
    }

    public static void validatePhoneNumberFormat(RequestData data, String field) {
        String phone = data.getString(field);
        if (phone != null && !phone.isEmpty() && !PHONE.matcher(phone).matches()) {
            throw ApiException.badRequest("Field '" + field + "' must be a valid phone number.");
        }
    }

    public static void validateFieldInChoices(RequestData data, String field, List<String> choices) {
        if (!choices.contains(data.getString(field))) {
            throw ApiException.badRequest("Field '" + field + "' must be one of " + String.join(", ", choices) + ".");
        }
    }

    public static LocalDate validateDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException | NullPointerException e) {
            throw ApiException.badRequest("Invalid date format. Use 'YYYY-MM-DD'.");
        }
    }
}
